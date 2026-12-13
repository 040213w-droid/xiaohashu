# 仅用于首次克隆。已有配置的工作目录不会被覆盖。
param([ValidateNotNullOrEmpty()][string]$MysqlUser = 'root')
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$source = Join-Path $root 'config-templates'
$plan = @(Get-ChildItem -LiteralPath $source -Recurse -File -Filter '*.example' | ForEach-Object {
    $path = $_.FullName.Substring($source.Length + 1) -replace '\.example$', ''
    [pscustomobject]@{ Template = $_.FullName; Target = Join-Path $root $path }
})
if (!$plan.Count) { throw '找不到 config-templates 中的配置模板。' }
$existing = @($plan | Where-Object { Test-Path -LiteralPath $_.Target })
if ($existing.Count -eq $plan.Count) {
    Write-Host '本地配置已存在，没有修改文件。'
    return
}
if ($existing.Count) {
    throw '检测到部分配置已存在。为防止覆盖文件或生成不匹配的密码，请在新副本初始化后手动合并缺失的配置。'
}

function Read-LocalSecret([string]$Label, [string]$Variable) {
    $value = [Environment]::GetEnvironmentVariable($Variable)
    if (!$value) {
        $secure = Read-Host $Label -AsSecureString
        $value = [Net.NetworkCredential]::new('', $secure).Password
    }
    if (!$value -or $value -match '[\r\n]') { throw "$Label 不能为空或包含换行。" }
    return $value
}

function New-LocalKey {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+','A').Replace('/','B')
}

$settings = @{
    MYSQL_USER = $MysqlUser
    MYSQL_PASSWORD = Read-LocalSecret 'MySQL 业务账号密码' 'XHS_MYSQL_PASSWORD'
    CANAL_DB_PASSWORD = Read-LocalSecret 'MySQL 中 canal 账号的密码' 'XHS_CANAL_DB_PASSWORD'
    REDIS_PASSWORD = New-LocalKey
    MINIO_PASSWORD = New-LocalKey
    DRUID_PASSWORD = New-LocalKey
    NACOS_IDENTITY = New-LocalKey
    NACOS_TOKEN = (New-LocalKey) + '='
}
foreach ($item in $plan) {
    $content = [IO.File]::ReadAllText($item.Template)
    $item | Add-Member -MemberType NoteProperty -Name Content -Value (
        [regex]::Replace($content, '@@([A-Z_]+)@@', {
            param($match)
            $key = $match.Groups[1].Value
            if (!$settings.ContainsKey($key)) { throw "未知配置项 $key" }
            $v = $settings[$key]
            switch -Wildcard ($item.Target) {
                '*.xml' { return [Security.SecurityElement]::Escape($v) }
                '*.properties' {
                    return (($v.ToCharArray() | ForEach-Object { '\u{0:x4}' -f [int]$_ }) -join '')
                }
                default { return $v.Replace("'", "''") }
            }
        })
    )
}
foreach ($item in $plan) {
    [IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($item.Target)) | Out-Null
    $encoding = [Text.UTF8Encoding]::new(($item.Target -like '*.ps1'))
    $stream = [IO.File]::Open($item.Target, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write)
    try {
        $writer = [IO.StreamWriter]::new($stream, $encoding)
        try { $writer.Write($item.Content) } finally { $writer.Dispose() }
    } finally { $stream.Dispose() }
}
Write-Host "已生成 $($plan.Count) 份本地配置，请勿上传生成的文件或打包整个工作目录。"
