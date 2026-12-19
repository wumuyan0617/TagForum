# TagForum 验收冒烟脚本（对真实环境执行）
# 覆盖验收路径：注册登录 → 选分区发帖打标 → 标签/关键字检索 → 评论回复点赞 → 管理员删违规评论
# 额外覆盖：浏览量自增、楼中楼不可点赞、禁言后不能发言、管理员删帖级联清理
#
# 前置：MySQL 已初始化，后端已启动（默认 http://localhost:8080/api）
# 用法：
#   powershell -ExecutionPolicy Bypass -File scripts/acceptance-smoke.ps1
#   powershell -ExecutionPolicy Bypass -File scripts/acceptance-smoke.ps1 -BaseUrl http://localhost:8080/api

param(
    [string]$BaseUrl = 'http://localhost:8080/api',
    [string]$AdminUsername = 'admin',
    [string]$AdminPassword = 'admin123'
)

$ErrorActionPreference = 'Stop'
$script:passed = 0
$script:failed = 0

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        $Body = $null,
        [string]$Token = $null
    )
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }

    $req = @{
        Uri             = "$BaseUrl$Path"
        Method          = $Method
        Headers         = $headers
        UseBasicParsing = $true
        TimeoutSec      = 30
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 10 -Compress
        # 以 UTF-8 字节发送，避免 Windows PowerShell 5.1 默认按 Latin-1 编码中文
        $req['Body'] = [System.Text.Encoding]::UTF8.GetBytes($json)
        $req['ContentType'] = 'application/json; charset=utf-8'
    }

    $resp = Invoke-WebRequest @req
    $raw = [System.Text.Encoding]::UTF8.GetString($resp.RawContentStream.ToArray())
    return $raw | ConvertFrom-Json
}

function Assert-True {
    param([string]$Name, [bool]$Condition, [string]$Detail = '')
    if ($Condition) {
        $script:passed++
        Write-Host "[PASS] $Name"
    } else {
        $script:failed++
        Write-Host "[FAIL] $Name  $Detail"
    }
}

$suffix = Get-Date -Format 'MMddHHmmss'
$username = "smoke$suffix"
$password = 'Smoke12345'
$nickname = "验收用户$suffix"
$tagName = "标签$suffix"
$postTitle = "验收帖子 $suffix"
$postContent = "验收正文 $suffix，用于验证搜索与帖子详情。"
$commentContent = "验收评论 $suffix"
$replyContent = "验收回复 $suffix"

Write-Host "=== TagForum 验收冒烟（$BaseUrl，标识 $suffix）==="

# 0. 分区列表
$sections = Invoke-Api -Method GET -Path '/sections'
Assert-True '服务可用：GET /sections 返回成功' ($sections.code -eq 0) "code=$($sections.code)"
Assert-True '种子分区存在（>=3）' ($sections.data.Count -ge 3) "count=$($sections.data.Count)"
$sectionId = $sections.data[0].id

# 1. 注册 + 登录
$reg = Invoke-Api -Method POST -Path '/auth/register' -Body @{
    username = $username; password = $password; nickname = $nickname
}
Assert-True '注册新用户' ($reg.code -eq 0) "code=$($reg.code) msg=$($reg.message)"

$login = Invoke-Api -Method POST -Path '/auth/login' -Body @{ username = $username; password = $password }
Assert-True '用户登录拿到 token' ($login.code -eq 0 -and $login.data.token) "code=$($login.code)"
$userToken = $login.data.token
$userId = $login.data.user.id

# 2. 发帖并打标（1 个新标签）
$created = Invoke-Api -Method POST -Path '/posts' -Token $userToken -Body @{
    sectionId = $sectionId; title = $postTitle; content = $postContent; newTags = @($tagName)
}
Assert-True '发帖并新建标签' ($created.code -eq 0) "code=$($created.code) msg=$($created.message)"
$postId = $created.data.id
$tagId = $created.data.tags[0].id
Assert-True '返回的标签是刚建的' ($created.data.tags.Count -eq 1 -and $created.data.tags[0].name -eq $tagName)
Assert-True '作者信息正确' ($created.data.author.nickname -eq $nickname)

# 3. 检索：关键字 + 标签
$search = Invoke-Api -Method GET -Path "/search?keyword=$suffix"
$found = @($search.data.list | Where-Object { $_.id -eq $postId })
Assert-True '关键字能搜到新帖' ($search.code -eq 0 -and $found.Count -ge 1)
$tagSearch = Invoke-Api -Method GET -Path "/tags?keyword=$suffix"
Assert-True '标签候选接口能搜到新标签' ($tagSearch.code -eq 0 -and (@($tagSearch.data | Where-Object { $_.name -eq $tagName }).Count -ge 1))
$tagPosts = Invoke-Api -Method GET -Path "/tags/$tagId/posts"
Assert-True '标签聚合页包含新帖' ($tagPosts.code -eq 0 -and (@($tagPosts.data.list | Where-Object { $_.id -eq $postId }).Count -ge 1))

# 4. 帖子详情：浏览量自增
$detail1 = Invoke-Api -Method GET -Path "/posts/$postId"
$detail2 = Invoke-Api -Method GET -Path "/posts/$postId"
Assert-True '帖子详情可读' ($detail1.code -eq 0 -and $detail1.data.content -eq $postContent)
Assert-True '浏览量每次 +1' ($detail2.data.viewCount -eq ($detail1.data.viewCount + 1)) "v1=$($detail1.data.viewCount) v2=$($detail2.data.viewCount)"

# 5. 评论 + 回复（楼中楼）
$comment = Invoke-Api -Method POST -Path "/posts/$postId/comments" -Token $userToken -Body @{ content = $commentContent }
Assert-True '发表一级评论' ($comment.code -eq 0) "code=$($comment.code) msg=$($comment.message)"
$commentId = $comment.data.id
$reply = Invoke-Api -Method POST -Path "/comments/$commentId/replies" -Token $userToken -Body @{ content = $replyContent }
Assert-True '回复评论（楼中楼）' ($reply.code -eq 0) "code=$($reply.code) msg=$($reply.message)"
$replyId = $reply.data.id

$comments = Invoke-Api -Method GET -Path "/posts/$postId/comments?page=1&size=10"
Assert-True '评论列表包含楼层与楼中楼' ($comments.code -eq 0 -and $comments.data.total -eq 2 -and $comments.data.rootTotal -eq 1 -and $comments.data.list[0].replies.Count -eq 1)
Assert-True '楼层含作者昵称' ($comments.data.list[0].author.nickname -eq $nickname)

# 6. 点赞：楼层可赞，楼中楼返回 40001
$like = Invoke-Api -Method POST -Path "/comments/$commentId/like" -Token $userToken
Assert-True '给楼层点赞' ($like.code -eq 0 -and $like.data.liked -eq $true -and $like.data.likeCount -eq 1)
$replyLike = Invoke-Api -Method POST -Path "/comments/$replyId/like" -Token $userToken
Assert-True '楼中楼不可点赞（40001）' ($replyLike.code -eq 40001) "code=$($replyLike.code)"

# 7. 管理员删违规评论（验收最后一步）
$adminLogin = Invoke-Api -Method POST -Path '/auth/login' -Body @{ username = $AdminUsername; password = $AdminPassword }
Assert-True '管理员登录' ($adminLogin.code -eq 0 -and $adminLogin.data.user.role -eq 'ADMIN') "code=$($adminLogin.code) msg=$($adminLogin.message)"
$adminToken = $adminLogin.data.token

$adminComments = Invoke-Api -Method GET -Path "/admin/comments?keyword=$suffix" -Token $adminToken
$targetComment = @($adminComments.data.list | Where-Object { $_.id -eq $commentId })
Assert-True '管理端评论审核列表能查到评论' ($adminComments.code -eq 0 -and $targetComment.Count -eq 1)
$delComment = Invoke-Api -Method DELETE -Path "/admin/comments/$commentId" -Token $adminToken
Assert-True '管理员删除违规评论（级联楼中楼）' ($delComment.code -eq 0) "code=$($delComment.code) msg=$($delComment.message)"
$afterDelete = Invoke-Api -Method GET -Path "/posts/$postId/comments"
Assert-True '删评论后评论数与楼中楼归零' ($afterDelete.data.total -eq 0 -and $afterDelete.data.rootTotal -eq 0)

# 8. 禁言：旧 token 立刻不能发评论；解禁后恢复
$mute = Invoke-Api -Method POST -Path "/admin/users/$userId/mute" -Token $adminToken -Body @{ muted = $true; hours = 1 }
Assert-True '管理员禁言用户' ($mute.code -eq 0 -and $mute.data.muted -eq $true)
$blocked = Invoke-Api -Method POST -Path "/posts/$postId/comments" -Token $userToken -Body @{ content = '禁言期间不应成功' }
Assert-True '禁言后旧 token 发评论返回 40302' ($blocked.code -eq 40302) "code=$($blocked.code)"
$unmute = Invoke-Api -Method POST -Path "/admin/users/$userId/mute" -Token $adminToken -Body @{ muted = $false }
Assert-True '管理员解禁用户' ($unmute.code -eq 0)
$allowed = Invoke-Api -Method POST -Path "/posts/$postId/comments" -Token $userToken -Body @{ content = '解禁后可以发言' }
Assert-True '解禁后可以发言' ($allowed.code -eq 0) "code=$($allowed.code)"

# 9. 管理员删帖：级联清理评论；清理测试数据
$delPost = Invoke-Api -Method DELETE -Path "/admin/posts/$postId" -Token $adminToken
Assert-True '管理员删帖' ($delPost.code -eq 0) "code=$($delPost.code)"
$searchAfter = Invoke-Api -Method GET -Path "/search?keyword=$suffix"
Assert-True '删帖后检索不到' (@($searchAfter.data.list | Where-Object { $_.id -eq $postId }).Count -eq 0)

Write-Host ''
Write-Host "=== 结果：通过 $($script:passed) 项，失败 $($script:failed) 项 ==="
if ($script:failed -gt 0) { exit 1 }
