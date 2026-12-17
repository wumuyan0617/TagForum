import assert from 'node:assert/strict'
import { after, test } from 'node:test'
import axios from 'axios'
import { createServer } from 'vite'

// 使用项目本身的 Vite 别名和 Axios Mock，不启动 HTTP 服务，不读写浏览器数据。
const vite = await createServer({
  server: { middlewareMode: true, watch: null, hmr: false },
  optimizeDeps: { noDiscovery: true },
})
after(async () => {
  delete globalThis.window
  await vite.close()
})
globalThis.window = { location: { origin: 'http://localhost' }, setTimeout: setImmediate }
const { installMock } = await vite.ssrLoadModule('/src/mocks/index.ts')
const client = axios.create({ baseURL: '/api' })
installMock(client)

async function request(method, url, data, token, expected = 0) {
  const headers = token ? { Authorization: 'Bearer ' + token } : {}
  const result = await client.request({ method, url, data, headers })
  assert.equal(result.data.code, expected, method + ' ' + url + ' ' + result.data.message)
  return result.data.data
}

test('注册和改密遵守同一套长度规则', async () => {
  const input = { username: 'new_user', password: 'abcdefgh', nickname: '用户' }
  for (const invalid of [{ username: 'a-b' }, { password: 'a'.repeat(7) }, { password: ' '.repeat(8) }]) {
    await request('POST', '/auth/register', { ...input, ...invalid }, null, 40001)
  }
  await request('POST', '/auth/register', input)
  const { token } = await request('POST', '/auth/login', input)
  const oldPassword = input.password
  await request('PUT', '/users/me', { oldPassword, newPassword: 'x'.repeat(33) }, token, 40001)
  await request('PUT', '/users/me', { oldPassword, newPassword: 'x'.repeat(32) }, token)
})

test('楼中楼计入评论数，只有一级楼层参与分页', async () => {
  const { token } = await request('POST', '/auth/login', { username: 'alice', password: 'alice123' })
  const post = await request('POST', '/posts', {
    title: '分页测试', content: '正文', sectionId: 1, tagIds: [1],
  }, token)
  const path = '/posts/' + post.id + '/comments'
  const root = await request('POST', path, { content: '楼层' }, token)
  for (let i = 0; i < 10; i++) {
    await request('POST', '/comments/' + root.id + '/replies', { content: '回复' + i }, token)
  }
  const page = await request('GET', path + '?size=10')
  assert.equal(page.total, 11)
  assert.equal(page.rootTotal, 1)
  assert.equal(page.list[0].replies.length, 10)
  assert.equal(page.list[0].replies[0].replyToNickname, root.author.nickname)
  await request('POST', '/comments/' + page.list[0].replies[0].id + '/like', null, token, 40001)
  assert.equal((await request('GET', '/posts/' + post.id)).commentCount, 11)
  const next = await request('POST', path, { content: '第二层' }, token)
  const second = await request('GET', path + '?size=1&page=2')
  assert.equal(second.rootTotal, 2)
  assert.equal(second.list[0].id, next.id)
  await request('DELETE', '/comments/' + root.id, null, token)
  const remaining = await request('GET', path)
  assert.equal(remaining.total, 1)
  assert.equal(remaining.rootTotal, 1)
})

test('限时禁言切换到永久或解禁后都清除期限', async () => {
  const { token } = await request('POST', '/auth/login', { username: 'admin', password: 'admin123' })
  const mute = (data) => request('POST', '/admin/users/2/mute', data, token)
  for (const muted of [true, false]) {
    assert.ok((await mute({ muted: true, hours: 1 })).muteUntil)
    const result = await mute({ muted })
    assert.equal(result.muted, muted)
    assert.equal(result.muteUntil, null)
  }
})
