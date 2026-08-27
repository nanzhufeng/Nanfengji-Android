param(
    [string]$OutputPath = (Join-Path $PSScriptRoot 'nanfeng-image-import-confirmation-test.png')
)

Add-Type -AssemblyName System.Drawing

function TextFromCodePoints([int[]]$CodePoints) {
    -join ($CodePoints | ForEach-Object { [char]$_ })
}

$width = 1080
$height = 1920
$bitmap = New-Object System.Drawing.Bitmap $width, $height
$graphics = [System.Drawing.Graphics]::FromImage($bitmap)
$graphics.Clear([System.Drawing.Color]::White)
$graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::ClearTypeGridFit

$titleFont = New-Object System.Drawing.Font('Microsoft YaHei', 68, [System.Drawing.FontStyle]::Bold)
$bodyFont = New-Object System.Drawing.Font('Microsoft YaHei', 48, [System.Drawing.FontStyle]::Regular)
$amountFont = New-Object System.Drawing.Font('Microsoft YaHei', 76, [System.Drawing.FontStyle]::Bold)
$primary = [System.Drawing.Brushes]::Black
$secondary = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(92, 92, 92))

try {
    $wechatPay = TextFromCodePoints @(0x5FAE, 0x4FE1, 0x652F, 0x4ED8)
    $paymentSuccess = TextFromCodePoints @(0x652F, 0x4ED8, 0x6210, 0x529F)
    $merchantLabel = TextFromCodePoints @(0x5546, 0x6237)
    $timeLabel = TextFromCodePoints @(0x65F6, 0x95F4)
    $graphics.DrawString($wechatPay, $titleFont, $primary, 92, 170)
    $graphics.DrawString($paymentSuccess, $titleFont, $primary, 92, 350)
    $graphics.DrawString("$merchantLabel  NF_TEST_IMPORT", $bodyFont, $primary, 92, 570)
    # CNY is deliberately used here: it exercises the parser's explicit-currency path
    # without depending on a platform font rendering the yen glyph as a Latin Y.
    $graphics.DrawString('CNY 1.23', $amountFont, $primary, 92, 760)
    $graphics.DrawString("$timeLabel  2026-07-12 12:34", $bodyFont, $primary, 92, 980)
    $graphics.DrawString('EMULATOR ONLY: image-import write/delete acceptance', $bodyFont, $secondary, 92, 1260)
    $bitmap.Save($OutputPath, [System.Drawing.Imaging.ImageFormat]::Png)
} finally {
    $secondary.Dispose()
    $titleFont.Dispose()
    $bodyFont.Dispose()
    $amountFont.Dispose()
    $graphics.Dispose()
    $bitmap.Dispose()
}
