# PF-008. Genera domain/FoodCatalogData.kt y docs/ALIMENTOS_TABLA.md desde USDA FoodData Central (SR Legacy).
# Uso (la carpeta es el CSV descomprimido de FoodData_Central_sr_legacy_food_csv_2018-04.zip):
#   .\scripts\generate-food-catalog.ps1 -DataDir C:\ruta\FoodData_Central_sr_legacy_food_csv_2018-04
# No inventa datos: cada nutriente y cada gramaje de porcion sale del CSV; si algo no coincide, el script falla.
param([Parameter(Mandatory = $true)][string]$DataDir)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$specPath = Join-Path $PSScriptRoot 'food-catalog-spec.txt'
$kotlinPath = Join-Path $root 'app\src\main\java\com\pacefit\ai\domain\FoodCatalogData.kt'
$tablePath = Join-Path $root 'docs\ALIMENTOS_TABLA.md'
$inv = [System.Globalization.CultureInfo]::InvariantCulture
$utf8 = New-Object System.Text.UTF8Encoding($false)

$spec = Get-Content $specPath -Encoding UTF8 | Where-Object { $_ -and -not $_.StartsWith('#') } | ForEach-Object {
    $f = $_.Split('|')
    if ($f.Count -ne 5) { throw "Linea invalida: $_" }
    [pscustomobject]@{ Fdc = $f[0].Trim(); NameEs = $f[1].Trim(); Category = $f[2].Trim(); Kind = $f[3].Trim(); Portions = $f[4] }
}
$ids = @{}; $spec | ForEach-Object { if ($ids.ContainsKey($_.Fdc)) { throw "FDC repetido: $($_.Fdc)" }; $ids[$_.Fdc] = $true }
if ($spec.Count -gt 100 -or $spec.Count -lt 50) { throw "El catalogo debe tener 50-100 alimentos; tiene $($spec.Count)" }

$foodRows = @{}
Import-Csv (Join-Path $DataDir 'food.csv') | ForEach-Object { if ($ids.ContainsKey($_.fdc_id)) { $foodRows[$_.fdc_id] = $_ } }
$nutCodes = @{ '1008' = 'kcal'; '1003' = 'protein'; '1004' = 'fat'; '1005' = 'carbs'; '1079' = 'fiber'; '2000' = 'sugars'; '1093' = 'sodium' }
$nutr = @{}
[System.IO.File]::ReadLines((Join-Path $DataDir 'food_nutrient.csv')) | ForEach-Object {
    if ($_ -match '^"\d+","(\d+)","(\d+)","([^"]*)"' -and $ids.ContainsKey($Matches[1]) -and $nutCodes.ContainsKey($Matches[2])) {
        if (-not $nutr.ContainsKey($Matches[1])) { $nutr[$Matches[1]] = @{} }
        $nutr[$Matches[1]][$nutCodes[$Matches[2]]] = [double]::Parse($Matches[3], $inv)
    }
}
$hdr = 'id', 'fdc_id', 'seq_num', 'amount', 'measure_unit_id', 'portion_description', 'modifier', 'gram_weight', 'data_points', 'footnote', 'min_year_acquired'
$portionRows = @{}
Import-Csv (Join-Path $DataDir 'food_portion.csv') | ForEach-Object { if ($ids.ContainsKey($_.fdc_id)) { if (-not $portionRows.ContainsKey($_.fdc_id)) { $portionRows[$_.fdc_id] = @() }; $portionRows[$_.fdc_id] += $_ } }

function KNum($v) { if ($null -eq $v) { 'null' } else { ([double]$v).ToString('0.0###', $inv) } }
function KStr($s) { '"' + ($s.Replace('\', '\\').Replace('"', '\"').Replace('$', '\$')) + '"' }

$entries = @(); $table = @()
foreach ($item in $spec) {
    $row = $foodRows[$item.Fdc]; if (-not $row) { throw "FDC $($item.Fdc) no esta en food.csv" }
    $n = $nutr[$item.Fdc]
    foreach ($req in 'kcal', 'protein', 'fat', 'carbs') { if (-not $n -or -not $n.ContainsKey($req)) { throw "FDC $($item.Fdc) ($($row.description)) sin $req" } }
    $ports = @()
    foreach ($p in $item.Portions.Split('^')) {
        $parts = $p.Split('~'); if ($parts.Count -ne 2) { throw "Porcion invalida en $($item.Fdc): $p" }
        $key = $parts[0]; $amount = $null
        if ($key -match '^(.*)@([0-9.]+)$') { $key = $Matches[1]; $amount = [double]::Parse($Matches[2], $inv) }
        $candidates = @($portionRows[$item.Fdc] | Where-Object { $_.modifier -eq $key -and ($null -eq $amount -or [math]::Abs([double]::Parse($_.amount, $inv) - $amount) -lt 1e-9) })
        if ($candidates.Count -lt 1) { throw "Porcion '$key' (cantidad $amount) no existe para FDC $($item.Fdc)" }
        $grams = [double]::Parse($candidates[0].gram_weight, $inv)
        $ports += [pscustomobject]@{ Label = $parts[1]; Grams = $grams; Modifier = $key }
    }
    $fiber = $null; if ($n.ContainsKey('fiber')) { $fiber = $n['fiber'] }
    $sugars = $null; if ($n.ContainsKey('sugars')) { $sugars = $n['sugars'] }
    $sodium = $null; if ($n.ContainsKey('sodium')) { $sodium = $n['sodium'] }
    $portKt = ($ports | ForEach-Object { "PortionSeed($(KStr $_.Label), $(KNum $_.Grams), $(KStr $_.Modifier))" }) -join ', '
    $entries += "        FoodSeed($($item.Fdc), $(KStr $item.NameEs), $(KStr $row.description), $(KStr $item.Category), $(if ($item.Kind -eq 'DRINK') { 'true' } else { 'false' }), $(KNum $n['kcal']), $(KNum $n['protein']), $(KNum $n['fat']), $(KNum $n['carbs']), $(KNum $fiber), $(KNum $sugars), $(KNum $sodium), listOf($portKt))"
    $table += "| $($item.Fdc) | $($item.NameEs) | $($item.Category) | $(if ($item.Kind -eq 'DRINK') { 'Bebida' } else { 'Alimento' }) | $(KNum $n['kcal']) | $(KNum $n['protein']) | $(KNum $n['fat']) | $(KNum $n['carbs']) | $(KNum $fiber) | $(KNum $sugars) | $(KNum $sodium) | $(($ports | ForEach-Object { '{0} = {1} g' -f $_.Label, (KNum $_.Grams) }) -join '; ') |"
}

$kt = New-Object System.Text.StringBuilder
[void]$kt.AppendLine('package com.pacefit.ai.domain')
[void]$kt.AppendLine('')
[void]$kt.AppendLine('// GENERADO por scripts/generate-food-catalog.ps1 desde USDA FoodData Central (SR Legacy). NO EDITAR A MANO.')
[void]$kt.AppendLine('// Valores por 100 g de parte comestible tal como los publica USDA; cada porcion usa gram_weight de food_portion.csv.')
[void]$kt.AppendLine('object FoodCatalogData {')
[void]$kt.AppendLine('    const val CATALOG_VERSION = 1')
[void]$kt.AppendLine('    const val SOURCE_NAME = "USDA FoodData Central, SR Legacy"')
[void]$kt.AppendLine('    const val SOURCE_RELEASE = "SR Legacy, abril de 2018 (fecha de publicacion en FDC: 2019-04-01)"')
[void]$kt.AppendLine('    const val SOURCE_LICENSE = "Dominio publico (CC0 1.0)"')
[void]$kt.AppendLine('    const val SOURCE_URL = "https://fdc.nal.usda.gov/"')
[void]$kt.AppendLine('')
$chunks = [math]::Ceiling($entries.Count / 25.0)
for ($c = 0; $c -lt $chunks; $c++) {
    $slice = $entries[($c * 25)..([math]::Min($entries.Count, ($c + 1) * 25) - 1)]
    [void]$kt.AppendLine("    private val part$($c + 1): List<FoodSeed> = listOf(")
    [void]$kt.AppendLine(($slice -join ",`n"))
    [void]$kt.AppendLine('    )')
    [void]$kt.AppendLine('')
}
[void]$kt.AppendLine('    val foods: List<FoodSeed> = ' + ((1..$chunks | ForEach-Object { "part$_" }) -join ' + '))
[void]$kt.AppendLine('}')
[System.IO.File]::WriteAllText($kotlinPath, $kt.ToString().Replace("`r`n", "`n"), $utf8)

$md = New-Object System.Text.StringBuilder
[void]$md.AppendLine('<!-- GENERADO por scripts/generate-food-catalog.ps1. No editar a mano. -->')
$i = [string][char]0x00ED; $u = [string][char]0x00FA   # el script es ASCII: PowerShell 5.1 lo leeria como ANSI
[void]$md.AppendLine("| FDC ID | Alimento | Categor${i}a | Tipo | kcal | Prot. g | Grasa g | Carb. g | Fibra g | Az${u}cares g | Sodio mg | Porciones documentadas (USDA food_portion) |")
[void]$md.AppendLine('|---:|---|---|---|---:|---:|---:|---:|---:|---:|---:|---|')
$table | ForEach-Object { [void]$md.AppendLine($_) }
[System.IO.File]::WriteAllText($tablePath, $md.ToString().Replace("`r`n", "`n"), $utf8)
"OK: $($spec.Count) alimentos"
