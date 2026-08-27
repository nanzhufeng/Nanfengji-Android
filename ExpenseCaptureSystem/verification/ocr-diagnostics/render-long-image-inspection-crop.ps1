param(
    [string]$SourcePath = (Join-Path $PSScriptRoot '..\image_import_samples\Screenshot_2026-05-20-19-26-41-63.jpg'),
    [int]$Top = 8000,
    [int]$Height = 3200,
    [string]$OutputPath = (Join-Path $PSScriptRoot 'long-image-inspection-crop.png')
)

Add-Type -AssemblyName System.Drawing

$source = [System.Drawing.Bitmap]::FromFile((Resolve-Path -LiteralPath $SourcePath))
try {
    $topBounded = [Math]::Max(0, [Math]::Min($Top, $source.Height - 1))
    $heightBounded = [Math]::Max(1, [Math]::Min($Height, $source.Height - $topBounded))
    $target = New-Object System.Drawing.Bitmap $source.Width, $heightBounded
    $graphics = [System.Drawing.Graphics]::FromImage($target)
    try {
        $graphics.DrawImage(
            $source,
            (New-Object System.Drawing.Rectangle 0, 0, $target.Width, $target.Height),
            (New-Object System.Drawing.Rectangle 0, $topBounded, $source.Width, $heightBounded),
            [System.Drawing.GraphicsUnit]::Pixel
        )
        $target.Save($OutputPath, [System.Drawing.Imaging.ImageFormat]::Png)
    } finally {
        $graphics.Dispose()
        $target.Dispose()
    }
} finally {
    $source.Dispose()
}
