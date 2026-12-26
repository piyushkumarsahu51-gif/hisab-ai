# Accuracy test for the local model. Run with Ollama open.
$system = @"
You read one sentence from an Indian shopkeeper and fill JSON fields.
intent: ENTRY to record something, QUESTION if asking about past records, else OTHER.
entryType: PURCHASE (maal came in), SALE (maal sold), PAYMENT_OUT (shop gave money),
PAYMENT_IN (shop received money), EXPENSE (shop cost such as bill or rent).
paymentMode: CREDIT means udhaar. Use null unless the sentence says how it was paid.
Use null for anything not said. Never guess.
"maal diya" means goods were given, so it is SALE. "paise diye" is PAYMENT_OUT.
Hindi number words: sawa do = 2.25, dedh = 1.5, dhai = 2.5, paune do = 1.75,
sade teen = 3.5. hazaar = 1000, lakh = 100000. So paune do lakh = 175000.
"@

$schema = @{
  type = "object"
  properties = @{
    intent      = @{ type = "string"; enum = @("ENTRY", "QUESTION", "OTHER") }
    entryType   = @{ type = @("string", "null"); enum = @("PURCHASE", "SALE", "PAYMENT_IN", "PAYMENT_OUT", "EXPENSE", $null) }
    party       = @{ type = @("string", "null") }
    amount      = @{ type = @("number", "null") }
    paymentMode = @{ type = @("string", "null"); enum = @("CASH", "UPI", "BANK", "CREDIT", $null) }
  }
  required = @("intent", "entryType", "party", "amount", "paymentMode")
}

# sentence => expected: type, party, amount, mode
$tests = [ordered]@{
  "Sahu Traders se 10000 ka maal udhaar aaya"      = "PURCHASE, Sahu Traders, 10000, CREDIT"
  "Ramesh ko dhai hazaar diye"                     = "PAYMENT_OUT, Ramesh, 2500, null"
  "Aaj 15000 ki sale hui"                          = "SALE, null, 15000, null"
  "Ramesh ne 500 wapas diye"                       = "PAYMENT_IN, Ramesh, 500, null"
  "Bijli ka bill 1200 UPI se bhara"                = "EXPENSE, null, 1200, UPI"
  "Sharma ji ko paune do lakh ka maal udhaar diya" = "SALE, Sharma ji, 175000, CREDIT"
  "Gupta ji ko sawa lakh ka maal diya"             = "SALE, Gupta ji, 125000, null"
  "Mohan ko sade teen hazaar diye"                 = "PAYMENT_OUT, Mohan, 3500, null"
  "Verma se paune teen hazaar ka maal aaya"        = "PURCHASE, Verma, 2750, null"
  "Sahu Traders se maal aaya"                      = "PURCHASE, Sahu Traders, null, null"
  "Sahu Traders se last maal kab liya tha?"        = "intent QUESTION"
}

foreach ($sentence in $tests.Keys) {
  $body = @{
    model = "gemma4:12b"; stream = $false; think = $false
    format = $schema; options = @{ temperature = 0 }
    messages = @(@{ role = "system"; content = $system }, @{ role = "user"; content = $sentence })
  } | ConvertTo-Json -Depth 10

  $time = Measure-Command {
    $reply = Invoke-RestMethod -Method Post http://localhost:11434/api/chat -ContentType "application/json" -Body $body
  }
  ""
  $sentence
  "  expected: " + $tests[$sentence]
  "  got:      " + $reply.message.content
  "  seconds:  " + [math]::Round($time.TotalSeconds, 1)
}
