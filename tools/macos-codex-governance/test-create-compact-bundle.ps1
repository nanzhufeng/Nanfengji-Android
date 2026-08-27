$ErrorActionPreference = 'Stop'

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$generator = Join-Path $PSScriptRoot 'create-compact-bundle.ps1'
$tempRoot = Join-Path ([System.IO.Path]::GetTempPath()) ('nanzhufeng-compact-bundle-test-' + [guid]::NewGuid().ToString('N'))
$bundle = Join-Path $tempRoot 'nanzhufeng-codex-governance.bundle'
$clone = Join-Path $tempRoot 'clone'

function Require-Path([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) {
        throw "Missing expected path: $Path"
    }
}

try {
    New-Item -ItemType Directory -Path $tempRoot | Out-Null
    & $generator -OutputPath $bundle
    Require-Path $bundle

    $overwriteRejected = $false
    try {
        & $generator -OutputPath $bundle
    } catch {
        $overwriteRejected = $true
    }
    if (-not $overwriteRejected) {
        throw 'Generator overwrote an existing Bundle without -Force.'
    }

    & $generator -OutputPath $bundle -Force
    Require-Path $bundle

    git clone --no-checkout $bundle $clone
    if ($LASTEXITCODE -ne 0) { throw 'Unable to clone compact Bundle.' }
    git -C $clone checkout HEAD
    if ($LASTEXITCODE -ne 0) { throw 'Unable to check out compact Bundle.' }

    $paths = @(git -C $clone ls-tree -r HEAD --name-only)
    foreach ($required in @(
        'AGENTS.md',
        'docs/app-development/architecture-baseline.md',
        'docs/app-development/incremental-governance-p1-p6.md',
        'docs/app-development/architecture-governance-sop.md',
        'tools/macos-codex-governance/install-governance.sh'
    )) {
        if ($paths -notcontains $required) {
            throw "Compact Bundle missing: $required"
        }
    }
    if ($paths | Where-Object { $_ -like 'ExpenseCaptureSystem/*' }) {
        throw 'Compact Bundle unexpectedly contains ExpenseCaptureSystem files.'
    }

    $gitBash = 'C:\Program Files\Git\bin\bash.exe'
    Require-Path $gitBash
    & $gitBash (Join-Path $clone 'tools/macos-codex-governance/test-install.sh')
    if ($LASTEXITCODE -ne 0) { throw 'Mac installer regression failed from compact Bundle.' }

    Write-Output 'PASS: compact governance Bundle'
}
finally {
    if (Test-Path -LiteralPath $tempRoot) {
        Remove-Item -LiteralPath $tempRoot -Recurse -Force
    }
}
