[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [string]$TruthCsv
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

if (-not (Test-Path -LiteralPath $TruthCsv -PathType Leaf)) {
    throw "找不到真相层 CSV：$TruthCsv"
}

function Get-TrimmedField {
    param(
        [Parameter(Mandatory)]
        [psobject]$Row,
        [Parameter(Mandatory)]
        [string]$Name
    )

    return ([string]$Row.PSObject.Properties[$Name].Value).Trim()
}

$rows = @(Import-Csv -LiteralPath $TruthCsv -Encoding utf8)
$requiredColumns = @('交易类型', '日期', '一级分类', '二级分类', '金额')
$availableColumns = if ($rows.Count -gt 0) {
    @($rows[0].PSObject.Properties.Name)
} else {
    @()
}
$missingColumns = @($requiredColumns | Where-Object { $_ -notin $availableColumns })
if ($missingColumns.Count -gt 0) {
    throw "真相层 CSV 缺少审计列：$($missingColumns -join '、')"
}

$expenses = @($rows | Where-Object { (Get-TrimmedField -Row $_ -Name '交易类型') -eq '支出' })
$expenseDates = [System.Collections.Generic.List[datetime]]::new()
$expenseAmounts = [System.Collections.Generic.List[decimal]]::new()
$invalidExpenseDateRows = 0
$invalidExpenseAmountRows = 0

foreach ($expense in $expenses) {
    $date = [datetime]::MinValue
    $dateText = Get-TrimmedField -Row $expense -Name '日期'
    if ([datetime]::TryParse(
        $dateText,
        [System.Globalization.CultureInfo]::GetCultureInfo('zh-CN'),
        [System.Globalization.DateTimeStyles]::AllowWhiteSpaces,
        [ref]$date
    )) {
        $expenseDates.Add($date)
    } else {
        $invalidExpenseDateRows += 1
    }

    $amount = [decimal]0
    $amountText = (Get-TrimmedField -Row $expense -Name '金额') -replace '[￥¥,\s]', ''
    if ([decimal]::TryParse(
        $amountText,
        [System.Globalization.NumberStyles]::Number,
        [System.Globalization.CultureInfo]::InvariantCulture,
        [ref]$amount
    )) {
        $expenseAmounts.Add($amount)
    } else {
        $invalidExpenseAmountRows += 1
    }
}

$legacyPairGroups = @(
    $expenses |
        Group-Object {
            "$(Get-TrimmedField -Row $_ -Name '一级分类') / $(Get-TrimmedField -Row $_ -Name '二级分类')"
        } |
        Sort-Object -Property @{ Expression = 'Count'; Descending = $true }, @{ Expression = 'Name'; Descending = $false }
)

$expenseDateRange = '无有效支出日期'
if ($expenseDates.Count -gt 0) {
    $dateBounds = $expenseDates | Measure-Object -Minimum -Maximum
    $expenseDateRange = [string]::Format(
        '{0} ~ {1}',
        $dateBounds.Minimum.ToString('yyyy-MM-dd'),
        $dateBounds.Maximum.ToString('yyyy-MM-dd')
    )
}

$expenseAmountTotal = '0.00'
$expenseAmountRange = '无有效支出金额'
if ($expenseAmounts.Count -gt 0) {
    $amountBounds = $expenseAmounts | Measure-Object -Sum -Minimum -Maximum
    $expenseAmountTotal = $amountBounds.Sum.ToString(
        '0.00',
        [System.Globalization.CultureInfo]::InvariantCulture
    )
    $expenseAmountRange = [string]::Format(
        '{0} ~ {1}',
        $amountBounds.Minimum.ToString('0.00', [System.Globalization.CultureInfo]::InvariantCulture),
        $amountBounds.Maximum.ToString('0.00', [System.Globalization.CultureInfo]::InvariantCulture)
    )
}

# 仅输出聚合统计与分类组合，不输出、复制或落盘任何原始流水。
Write-Output "totalRows = $($rows.Count)"
Write-Output "expenseRows = $($expenses.Count)"
Write-Output "expenseDateRange = $expenseDateRange"
Write-Output "invalidExpenseDateRows = $invalidExpenseDateRows"
Write-Output "expenseAmountTotal = $expenseAmountTotal"
Write-Output "expenseAmountRange = $expenseAmountRange"
Write-Output "invalidExpenseAmountRows = $invalidExpenseAmountRows"
Write-Output "distinctLegacyPairs = $($legacyPairGroups.Count)"
Write-Output 'legacyPairs:'
$legacyPairGroups | ForEach-Object {
    Write-Output "  $($_.Name):$($_.Count)"
}

