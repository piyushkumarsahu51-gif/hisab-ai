# Run while the backend is running with the dev profile.
# Each run adds new entries, so balances grow if you run it again.
$api = "http://localhost:8080/api"

$parties = Invoke-RestMethod "$api/parties"
$sahu = $parties | Where-Object { $_.name -eq "Sahu Traders" }
if (-not $sahu) {
    $sahu = Invoke-RestMethod -Method Post "$api/parties" -ContentType "application/json" -Body '{"name":"Sahu Traders"}'
}

function Add-Entry($type, $mode, $amount, $key) {
    $body = @{ entryType = $type; paymentMode = $mode; partyId = $sahu.id; amount = $amount } | ConvertTo-Json
    Invoke-RestMethod -Method Post "$api/entries" -ContentType "application/json" -Headers @{ "Idempotency-Key" = $key } -Body $body
}

$key = [guid]::NewGuid().ToString()
$first = Add-Entry "PURCHASE" "CREDIT" 10000 $key
$retry = Add-Entry "PURCHASE" "CREDIT" 10000 $key
"Retry saved only once: " + ($first.id -eq $retry.id)

Add-Entry "PAYMENT_OUT" "CASH" 4000 ([guid]::NewGuid().ToString()) | Out-Null

"Balances (negative means you owe them):"
Invoke-RestMethod "$api/balances" | Format-Table name, balance
