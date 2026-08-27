[CmdletBinding()]
param(
    [string]$OutputPath = (Join-Path ([Environment]::GetFolderPath('Desktop')) 'nanzhufeng-codex-governance.bundle'),
    [switch]$Force
)

$ErrorActionPreference = 'Stop'

function Invoke-Git {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    & git @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Git command failed: git $($Arguments -join ' ')"
    }
}

if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    throw 'Git is required to create a compact governance Bundle.'
}

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$output = [System.IO.Path]::GetFullPath($OutputPath)
$outputDirectory = Split-Path -Parent $output
if (-not (Test-Path -LiteralPath $outputDirectory -PathType Container)) {
    throw "Output directory does not exist: $outputDirectory"
}
if ((Test-Path -LiteralPath $output) -and -not $Force) {
    throw "Bundle already exists: $output. Re-run with -Force to replace it."
}

$whiteList = @(
    'AGENTS.md',
    'docs/app-development',
    'docs/superpowers/specs/2026-07-15-universal-app-development-governance-design.md',
    'docs/superpowers/specs/2026-07-15-macos-codex-governance-bootstrap-design.md',
    'docs/superpowers/specs/2026-07-15-compact-governance-bundle-design.md',
    'docs/superpowers/plans/2026-07-15-universal-app-development-governance.md',
    'docs/superpowers/plans/2026-07-15-macos-codex-governance-bootstrap.md',
    'docs/superpowers/plans/2026-07-15-compact-governance-bundle.md',
    'tools/macos-codex-governance'
)
foreach ($relativePath in $whiteList) {
    $source = Join-Path $repoRoot $relativePath
    if (-not (Test-Path -LiteralPath $source)) {
        throw "Missing governance source: $relativePath"
    }
}

$temporaryRoot = Join-Path ([System.IO.Path]::GetTempPath()) ('nanzhufeng-compact-governance-' + [guid]::NewGuid().ToString('N'))
$releaseRepository = Join-Path $temporaryRoot 'release'
try {
    New-Item -ItemType Directory -Path $releaseRepository -Force | Out-Null
    foreach ($relativePath in $whiteList) {
        $source = Join-Path $repoRoot $relativePath
        $destination = Join-Path $releaseRepository $relativePath
        New-Item -ItemType Directory -Path (Split-Path -Parent $destination) -Force | Out-Null
        Copy-Item -LiteralPath $source -Destination $destination -Recurse -Force
    }

    Invoke-Git init --initial-branch=main $releaseRepository
    Invoke-Git -C $releaseRepository config user.name 'Nanzhufeng Governance Export'
    Invoke-Git -C $releaseRepository config user.email 'governance-export@local.invalid'
    Invoke-Git -C $releaseRepository add --all
    Invoke-Git -C $releaseRepository commit -m 'governance: portable macos bundle'

    if (Test-Path -LiteralPath $output) {
        Remove-Item -LiteralPath $output -Force
    }
    Invoke-Git -C $releaseRepository bundle create $output HEAD
    Invoke-Git -C $releaseRepository bundle verify $output

    Write-Output "Created compact governance Bundle: $output"
}
finally {
    if (Test-Path -LiteralPath $temporaryRoot) {
        Remove-Item -LiteralPath $temporaryRoot -Recurse -Force
    }
}
