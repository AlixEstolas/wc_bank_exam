$BackendBase = "http://localhost:8089"

function Invoke-Api {
    param(
        [string] $Method,
        [string] $Url,
        [string] $Body,
        [string] $CustomerId
    )
    try {
        $request = @{
            Uri             = $Url
            Method          = $Method
            UseBasicParsing = $true
        }
        if ($PSBoundParameters.ContainsKey('Body')) {
            $request["Body"] = $Body
            $request["ContentType"] = "application/json"
        }
        if ($PSBoundParameters.ContainsKey('CustomerId')) {
            $request["Headers"] = @{ "X-Customer-Id" = $CustomerId }
        }
        $response = Invoke-WebRequest @request
        return [pscustomobject]@{
            StatusCode = [int]$response.StatusCode
            Content    = $response.Content
            Headers    = $response.Headers
        }
    } catch {
        $statusCode = $null
        if ($null -ne $_.Exception.Response) {
            try { $statusCode = [int]$_.Exception.Response.StatusCode } catch { $statusCode = $null }
        }
        return [pscustomobject]@{
            StatusCode = $statusCode
            Content    = $_.Exception.Message
            Headers    = $null
        }
    }
}

function Get-HeaderValues {
    param(
        $Headers,
        [string] $Name
    )
    $values = @()
    if ($null -eq $Headers) { return $values }
    $raw = $null
    try { $raw = $Headers[$Name] } catch { $raw = $null }
    if ($null -eq $raw) {
        try {
            foreach ($key in $Headers.Keys) {
                if ($key -eq $Name) {
                    $raw = $Headers[$key]
                    break
                }
            }
        } catch { }
    }
    if ($null -eq $raw) { return $values }
    foreach ($item in @($raw)) {
        foreach ($part in ([string]$item).Split(',')) {
            $part = $part.Trim()
            if (-not [string]::IsNullOrEmpty($part)) { $values += $part }
        }
    }
    return $values
}

function Get-PendingInfo {
    param(
        $Headers,
        [string] $Name
    )
    $values = Get-HeaderValues -Headers $Headers -Name $Name
    $pending = ($values.Count -gt 0) -and ($values[0] -eq "true")
    $newValue = $null
    if ($pending -and $values.Count -gt 1) { $newValue = $values[1] }
    return [pscustomobject]@{
        Pending  = $pending
        NewValue = $newValue
    }
}

function Write-ControlValue {
    param(
        [string] $Text,
        [bool] $Pending,
        [string] $NewValue
    )
    if ($Pending) {
        Write-Host $Text.TrimEnd() -NoNewline
        if ([string]::IsNullOrWhiteSpace($NewValue)) {
            Write-Host " (pending)" -ForegroundColor Yellow
        } else {
            Write-Host " (pending - $NewValue)" -ForegroundColor Yellow
        }
    } else {
        Write-Host $Text
    }
}

function Write-EditorValue {
    param(
        [string] $Text,
        [bool] $Modified
    )
    if ($Modified) {
        Write-Host $Text.TrimEnd() -NoNewline
        Write-Host " (Modified)" -ForegroundColor Yellow
    } else {
        Write-Host $Text
    }
}

function Format-PhpAmount {
    param($Amount)
    $invariant = [System.Globalization.CultureInfo]::InvariantCulture
    if ($null -eq $Amount) { return "PHP -" }
    return "PHP " + ([decimal]$Amount).ToString("N2", $invariant)
}

function Test-IsCreditCard {
    param([string] $CardType)
    if ([string]::IsNullOrWhiteSpace($CardType)) { return $false }
    return $CardType.Trim().ToLower() -eq "credit"
}

function Clear-Screen {
    try { Clear-Host -ErrorAction Stop } catch { }
}

function Set-Notice {
    param(
        [string] $Message,
        [string] $Color = "White"
    )
    $script:Notice = $Message
    $script:NoticeColor = $Color
}

function Start-Screen {
    Clear-Screen
    if (-not [string]::IsNullOrWhiteSpace($script:Notice)) {
        Write-Host $script:Notice -ForegroundColor $script:NoticeColor
        Write-Host ""
    }
    $script:Notice = $null
    $script:NoticeColor = "White"
}

function Get-UserLabel {
    param($Data)
    if ([string]::IsNullOrWhiteSpace($Data.username)) {
        return "$($Data.userId)"
    }
    return "$($Data.username) ($($Data.userId))"
}

function Show-UserCards {
    while ($true) {
        Start-Screen
        $userId = Read-Host "Enter user ID"
        if ($null -eq $userId) { return }
        $userId = $userId.Trim()
        if ([string]::IsNullOrWhiteSpace($userId)) {
            Set-Notice "No user ID entered." "Yellow"
            return
        }

        $url = "$BackendBase/user/$([uri]::EscapeDataString($userId))"
        $result = Invoke-Api -Method Get -Url $url

        if ($null -eq $result.StatusCode) {
            Set-Notice "Could not reach backend at $BackendBase." "Red"
            return
        }
        if ($result.StatusCode -eq 408) {
            Set-Notice "Request timed out - please try again." "Yellow"
            continue
        }
        if ($result.StatusCode -eq 404) {
            Set-Notice "User '$userId' not found." "Yellow"
            return
        }
        if ($result.StatusCode -ne 200) {
            Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
            return
        }
        break
    }

    $data = $result.Content | ConvertFrom-Json
    $cards = @($data.ownedCards)
    if ($cards.Count -eq 0) {
        Start-Screen
        Write-Host "User: $(Get-UserLabel $data)"
        Write-Host "  (no cards owned)"
        Write-Host ""
        Read-Host "Press Enter to go back" | Out-Null
        return
    }

    while ($true) {
        Start-Screen
        Write-Host "User: $(Get-UserLabel $data)"
        Write-Host "Cards owned ($($cards.Count)):"
        for ($i = 0; $i -lt $cards.Count; $i++) {
            Write-Host "  $($i + 1). $($cards[$i])"
        }
        Write-Host ""
        $pick = Read-Host "Select a card (1-$($cards.Count), blank to go back)"
        if ($null -eq $pick) { return }
        $pick = $pick.Trim()
        if ([string]::IsNullOrWhiteSpace($pick)) { return }
        $index = 0
        if (-not [int]::TryParse($pick, [ref]$index) -or $index -lt 1 -or $index -gt $cards.Count) {
            Set-Notice "Invalid selection." "Yellow"
            continue
        }
        $outcome = Show-CardPage -CardId $cards[$index - 1] -UserId $data.userId
        if ($outcome -eq "created") {
            while ($true) {
                Start-Screen
                $refresh = Invoke-Api -Method Get -Url "$BackendBase/user/$([uri]::EscapeDataString($data.userId))"
                if ($null -eq $refresh.StatusCode) {
                    Set-Notice "Could not reach backend at $BackendBase." "Red"
                    break
                }
                if ($refresh.StatusCode -eq 408) {
                    Set-Notice "Request timed out - please try again." "Yellow"
                    continue
                }
                if ($refresh.StatusCode -eq 200 -and -not [string]::IsNullOrWhiteSpace($refresh.Content)) {
                    $data = $refresh.Content | ConvertFrom-Json
                    $cards = @($data.ownedCards)
                    break
                }
                Set-Notice "Backend returned $($refresh.StatusCode): $($refresh.Content)" "Red"
                break
            }
        }
    }
}

function Show-CardPage {
    param(
        [string] $CardId,
        [string] $UserId
    )
    while ($true) {
        $result = Invoke-Api -Method Get -Url "$BackendBase/cards/$([uri]::EscapeDataString($CardId))" -CustomerId $UserId
        if ($null -eq $result.StatusCode) {
            Set-Notice "Could not reach backend at $BackendBase." "Red"
            return
        }
        if ($result.StatusCode -eq 408) {
            Set-Notice "Request timed out - please try again." "Yellow"
            return
        }
        if ($result.StatusCode -eq 404) {
            Set-Notice "Card '$CardId' not found." "Yellow"
            return
        }
        if ($result.StatusCode -ne 200) {
            Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
            return
        }
        if ([string]::IsNullOrWhiteSpace($result.Content)) {
            Set-Notice "Card '$CardId' not found." "Yellow"
            return
        }

        $card = $result.Content | ConvertFrom-Json
        $lockPending = Get-PendingInfo -Headers $result.Headers -Name "pendingLock"
        $onlinePending = Get-PendingInfo -Headers $result.Headers -Name "pendingOnline"
        $overseasPending = Get-PendingInfo -Headers $result.Headers -Name "pendingOverseas"
        $atmPending = Get-PendingInfo -Headers $result.Headers -Name "pendingAtm"
        $limitPending = Get-PendingInfo -Headers $result.Headers -Name "pendingLimit"
        $cardTypeText = [string]$card.cardType
        if ($null -eq $card.cardType) { $cardTypeText = "" }
        $cardTypeText = $cardTypeText.Trim()
        $cardName = "Card $($card.cardId)"
        if (-not [string]::IsNullOrWhiteSpace($cardTypeText)) {
            $typeLabel = $cardTypeText.Substring(0, 1).ToUpper() + $cardTypeText.Substring(1).ToLower()
            $cardName = "$cardName ($typeLabel)"
        }

        $operation = "lock"
        $label = "Lock"
        if ($card.lock -eq $true) {
            $operation = "unlock"
            $label = "Unlock"
        }

        while ($true) {
            Start-Screen
            Write-Host $cardName
            if (-not [string]::IsNullOrWhiteSpace([string]$card.parentCard)) {
                Write-Host "  Cardholder name:       $($card.cardholderName)"
                Write-Host "  Expiry:                $($card.expiry)"
                Write-Host "  Parent card:           $($card.parentCard)"
            }
            Write-ControlValue -Text "  Locked:                $($card.lock)" -Pending $lockPending.Pending -NewValue $lockPending.NewValue
            Write-ControlValue -Text "  Online:                $($card.online)" -Pending $onlinePending.Pending -NewValue $onlinePending.NewValue
            Write-ControlValue -Text "  Overseas:              $($card.overseas)" -Pending $overseasPending.Pending -NewValue $overseasPending.NewValue
            Write-ControlValue -Text "  ATM:                   $($card.atm)" -Pending $atmPending.Pending -NewValue $atmPending.NewValue
            Write-ControlValue -Text "  Per-transaction limit: $($card.perTransactionLimit)" -Pending $limitPending.Pending -NewValue $limitPending.NewValue
            Write-Host ""
            Write-Host "  [e] Edit controls"
            Write-Host "  [l] $label this card"
            Write-Host "  [t] Transactions"
            Write-Host "  [i] Installment loans"
            Write-Host "  [v] Request virtual card"
            Write-Host "  [b] Back"
            $action = Read-Host "Choose an action"
            if ($null -eq $action) { return }
            $action = $action.Trim()
            if ($action -match '^(e|edit)$') {
                $editorResult = Show-ControlsEditor -Card $card -CardId $CardId -UserId $UserId
                if ($editorResult -eq "done") { return }
                if ($editorResult -eq "reload") { break }
                continue
            }
            if ($action -match '^(l|lock|unlock)$') {
                if (Set-CardLock -CardId $CardId -Operation $operation -UserId $UserId) { break }
                continue
            }
            if ($action -match '^(t|transactions)$') {
                Show-Transactions -CardId $CardId -CardType $cardTypeText -UserId $UserId
                continue
            }
            if ($action -match '^(i|loans)$') {
                Show-Loans -CardId $CardId -UserId $UserId
                continue
            }
            if ($action -match '^(v|virtual|virtual-card)$') {
                if ((New-VirtualCard -UserId $UserId -ParentCardId $CardId) -eq "created") { return "created" }
                continue
            }
            if ($action -match '^(b|back)?$') { return }
            Set-Notice "Invalid option." "Yellow"
        }
    }
}

function Show-Transactions {
    param(
        [string] $CardId,
        [string] $CardType,
        [string] $UserId
    )
    $invariant = [System.Globalization.CultureInfo]::InvariantCulture
    while ($true) {
        Clear-Screen
        Write-Host "Loading transactions..."
        $result = Invoke-Api -Method Get -Url "$BackendBase/cards/$([uri]::EscapeDataString($CardId))/fake-transactions" -CustomerId $UserId
        if ($null -eq $result.StatusCode) {
            Set-Notice "Could not reach backend at $BackendBase." "Red"
            return
        }
        if ($result.StatusCode -eq 408) {
            Set-Notice "Request timed out - please try again." "Yellow"
            return
        }
        if ($result.StatusCode -eq 404) {
            Set-Notice "Transactions not found for card '$CardId'." "Yellow"
            return
        }
        if ($result.StatusCode -ne 200) {
            Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
            return
        }

        $transactions = @()
        if (-not [string]::IsNullOrWhiteSpace($result.Content)) {
            $parsed = $result.Content | ConvertFrom-Json
            if ($null -ne $parsed) { $transactions = @($parsed) }
        }
        if ($transactions.Count -eq 0) {
            Start-Screen
            Write-Host "Transactions - card $CardId"
            Write-Host "  (no transactions)"
            Write-Host ""
            Read-Host "Press Enter to go back" | Out-Null
            return
        }

        while ($true) {
            Start-Screen
            Write-Host "Transactions - card $CardId"
            for ($i = 0; $i -lt $transactions.Count; $i++) {
                $t = $transactions[$i]
                $dateText = [string]$t.transactionDate
                if ($null -ne $t.transactionDate) {
                    try { $dateText = ([datetime]$t.transactionDate).ToLocalTime().ToString("yyyy-MM-dd HH:mm", $invariant) } catch { }
                }
                $line = "  {0,2}. {1}  {2,-16}  {3,-12}  {4}" -f ($i + 1), $dateText, ([string]$t.merchant), ([string]$t.category), (Format-PhpAmount $t.amount)
                if ($null -ne $t.installment) {
                    $termText = ""
                    if ($null -ne $t.installment.termMonths) { $termText = " - $([int]$t.installment.termMonths) months" }
                    Write-Host $line.TrimEnd() -NoNewline
                    Write-Host " (Installment$termText)" -ForegroundColor Yellow
                } else {
                    Write-Host $line
                }
            }
            Write-Host ""
            $pick = Read-Host "Select a transaction (1-$($transactions.Count), blank to go back)"
            if ($null -eq $pick) { return }
            $pick = $pick.Trim()
            if ([string]::IsNullOrWhiteSpace($pick)) { return }
            $index = 0
            if (-not [int]::TryParse($pick, [ref]$index) -or $index -lt 1 -or $index -gt $transactions.Count) {
                Set-Notice "Invalid selection." "Yellow"
                continue
            }
            $transaction = $transactions[$index - 1]
            if (-not (Test-IsCreditCard -CardType $CardType)) {
                Set-Notice "Installment conversion is only available for credit cards." "Yellow"
                continue
            }
            if ($null -ne $transaction.installment) {
                $termText = ""
                if ($null -ne $transaction.installment.termMonths) { $termText = " ($([int]$transaction.installment.termMonths) months)" }
                Set-Notice "This transaction is already on an installment plan$termText." "Yellow"
                continue
            }
            $outcome = Show-InstallmentOptions -CardId $CardId -Transaction $transaction -UserId $UserId
            if ($outcome -eq "reload") { break }
        }
    }
}

function Show-InstallmentOptions {
    param(
        [string] $CardId,
        $Transaction,
        [string] $UserId
    )
    $invariant = [System.Globalization.CultureInfo]::InvariantCulture
    $transactionId = [string]$Transaction.transactionId
    Clear-Screen
    Write-Host "Loading installment options..."
    $url = "$BackendBase/cards/$([uri]::EscapeDataString($CardId))/fake-transactions/$([uri]::EscapeDataString($transactionId))/installment-options"
    $result = Invoke-Api -Method Get -Url $url -CustomerId $UserId
    if ($null -eq $result.StatusCode) {
        Set-Notice "Could not reach backend at $BackendBase." "Red"
        return "stay"
    }
    if ($result.StatusCode -eq 408) {
        Set-Notice "Request timed out - please try again." "Yellow"
        return "stay"
    }
    if ($result.StatusCode -eq 404) {
        Set-Notice "Installment options not found for transaction '$transactionId'." "Yellow"
        return "stay"
    }
    if ($result.StatusCode -ne 200) {
        Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
        return "stay"
    }

    $data = $result.Content | ConvertFrom-Json
    $options = @()
    if ($null -ne $data.options) { $options = @($data.options) }
    while ($true) {
        Start-Screen
        Write-Host "Installment options - transaction $transactionId"
        Write-Host "  Merchant: $($Transaction.merchant)"
        Write-Host "  Amount:   $(Format-PhpAmount $data.amount)"
        Write-Host ""
        if ($options.Count -eq 0) {
            Write-Host "  (no installment options)"
            Write-Host ""
            Read-Host "Press Enter to go back" | Out-Null
            return "stay"
        }
        for ($i = 0; $i -lt $options.Count; $i++) {
            $opt = $options[$i]
            $rateText = ([decimal]$opt.monthlyInterestRatePercent).ToString("0.00", $invariant)
            $line = "  {0,2}. {1,2} months - {2}% monthly interest" -f ($i + 1), ([int]$opt.termMonths), $rateText
            if ($null -ne $opt.monthlyPayment) {
                $line = "$line - $(Format-PhpAmount $opt.monthlyPayment)/month"
            }
            Write-Host $line
        }
        Write-Host ""
        $pick = Read-Host "Select an installment option (1-$($options.Count), blank to go back)"
        if ($null -eq $pick) { return "stay" }
        $pick = $pick.Trim()
        if ([string]::IsNullOrWhiteSpace($pick)) { return "stay" }
        $index = 0
        if (-not [int]::TryParse($pick, [ref]$index) -or $index -lt 1 -or $index -gt $options.Count) {
            Set-Notice "Invalid selection." "Yellow"
            continue
        }
        $termMonths = [int]$options[$index - 1].termMonths
        $monthlyText = Format-PhpAmount $options[$index - 1].monthlyPayment
        $body = (@{ termMonths = $termMonths } | ConvertTo-Json -Compress)
        $postUrl = "$BackendBase/cards/$([uri]::EscapeDataString($CardId))/fake-transactions/$([uri]::EscapeDataString($transactionId))/installments"
        Clear-Screen
        Write-Host "Creating installment plan..."
        $result = Invoke-Api -Method Post -Url $postUrl -Body $body -CustomerId $UserId
        if ($null -eq $result.StatusCode) {
            Set-Notice "Could not reach backend at $BackendBase." "Red"
            continue
        }
        if ($result.StatusCode -eq 201 -or $result.StatusCode -eq 200) {
            Set-Notice "$termMonths-month installment plan created ($monthlyText/month)."
            return "reload"
        }
        if ($result.StatusCode -eq 408) {
            Set-Notice "Request timed out - couldn't confirm the installment plan. Please try again." "Yellow"
            return "reload"
        }
        if ($result.StatusCode -eq 409) {
            Set-Notice "This transaction can no longer be converted - it may already be on an installment plan." "Yellow"
            return "reload"
        }
        if ($result.StatusCode -eq 400) {
            Set-Notice "Invalid installment option." "Yellow"
            continue
        }
        if ($result.StatusCode -eq 404) {
            Set-Notice "Transaction '$transactionId' not found." "Yellow"
            return "reload"
        }
        Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
        continue
    }
}

function Show-Loans {
    param([string] $CardId, [string] $UserId)
    $invariant = [System.Globalization.CultureInfo]::InvariantCulture
    Clear-Screen
    Write-Host "Loading installment loans..."
    $result = Invoke-Api -Method Get -Url "$BackendBase/cards/$([uri]::EscapeDataString($CardId))/fake-loans" -CustomerId $UserId
    if ($null -eq $result.StatusCode) {
        Set-Notice "Could not reach backend at $BackendBase." "Red"
        return
    }
    if ($result.StatusCode -eq 408) {
        Set-Notice "Request timed out - please try again." "Yellow"
        return
    }
    if ($result.StatusCode -eq 404) {
        Set-Notice "Loans not found for card '$CardId'." "Yellow"
        return
    }
    if ($result.StatusCode -ne 200) {
        Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
        return
    }

    $loans = @()
    if (-not [string]::IsNullOrWhiteSpace($result.Content)) {
        $parsed = $result.Content | ConvertFrom-Json
        if ($null -ne $parsed) { $loans = @($parsed) }
    }
    Start-Screen
    Write-Host "Installment loans - card $CardId"
    if ($loans.Count -eq 0) {
        Write-Host "  (no installment loans)"
    } else {
        for ($i = 0; $i -lt $loans.Count; $i++) {
            $loan = $loans[$i]
            $dateText = [string]$loan.convertedAt
            if ($null -ne $loan.convertedAt) {
                try { $dateText = ([datetime]$loan.convertedAt).ToLocalTime().ToString("yyyy-MM-dd HH:mm", $invariant) } catch { }
            }
            Write-Host ("  {0,2}. {1}  {2,-16}  {3,2} months  {4}/month  total {5}  (purchase {6})" -f ($i + 1), $dateText, ([string]$loan.merchant), ([int]$loan.termMonths), (Format-PhpAmount $loan.monthlyPayment), (Format-PhpAmount $loan.totalPayable), (Format-PhpAmount $loan.amount))
        }
    }
    Write-Host ""
    Read-Host "Press Enter to go back" | Out-Null
}

function Show-EditControlsScreen {
    param(
        [string] $CardId,
        [bool] $Online,
        [bool] $Overseas,
        [bool] $Atm,
        [string] $LimitText,
        [bool] $OnlineModified,
        [bool] $OverseasModified,
        [bool] $AtmModified,
        [bool] $LimitModified
    )
    Start-Screen
    Write-Host "Edit controls - card $CardId"
    Write-EditorValue -Text "  Online:                $Online" -Modified $OnlineModified
    Write-EditorValue -Text "  Overseas:              $Overseas" -Modified $OverseasModified
    Write-EditorValue -Text "  ATM:                   $Atm" -Modified $AtmModified
    Write-EditorValue -Text "  Per-transaction limit: $LimitText" -Modified $LimitModified
    Write-Host "  [o] Toggle Online"
    Write-Host "  [v] Toggle Overseas"
    Write-Host "  [a] Toggle ATM"
    Write-Host "  [l] Set per-transaction limit"
    Write-Host "  [s] Save changes"
    Write-Host "  [c] Cancel"
}

function Show-ControlsEditor {
    param(
        $Card,
        [string] $CardId,
        [string] $UserId
    )
    $origOnline = [bool]$Card.online
    $origOverseas = [bool]$Card.overseas
    $origAtm = [bool]$Card.atm
    $origLimit = $null
    if ($null -ne $Card.perTransactionLimit) { $origLimit = [decimal]$Card.perTransactionLimit }

    $online = $origOnline
    $overseas = $origOverseas
    $atm = $origAtm
    $limit = $origLimit
    $invariant = [System.Globalization.CultureInfo]::InvariantCulture

    while ($true) {
        $changed = ($online -ne $origOnline) -or ($overseas -ne $origOverseas) -or ($atm -ne $origAtm) -or ($limit -ne $origLimit)
        $limitText = "(not set)"
        if ($null -ne $limit) { $limitText = $limit.ToString($invariant) }
        $screen = @{
            CardId           = $CardId
            Online           = $online
            Overseas         = $overseas
            Atm              = $atm
            LimitText        = $limitText
            OnlineModified   = ($online -ne $origOnline)
            OverseasModified = ($overseas -ne $origOverseas)
            AtmModified      = ($atm -ne $origAtm)
            LimitModified    = ($limit -ne $origLimit)
        }
        Show-EditControlsScreen @screen
        $choice = Read-Host "Choose an option"
        if ($null -eq $choice) { return "stay" }
        $choice = $choice.Trim()
        if ($choice -match '^(o|online)$') {
            $online = -not $online
            continue
        }
        if ($choice -match '^(v|overseas)$') {
            $overseas = -not $overseas
            continue
        }
        if ($choice -match '^(a|atm)$') {
            $atm = -not $atm
            continue
        }
        if ($choice -match '^(l|limit)$') {
            while ($true) {
                Show-EditControlsScreen @screen
                $entry = Read-Host "New per-transaction limit (blank to keep)"
                if ($null -eq $entry) { break }
                $entry = $entry.Trim()
                if ([string]::IsNullOrWhiteSpace($entry)) { break }
                if ($entry -notmatch '^\d+(\.\d{1,2})?$') {
                    Set-Notice "Invalid amount. Enter a number with up to 2 decimal places." "Yellow"
                    continue
                }
                $candidate = [decimal]::Parse($entry, $invariant)
                if (($candidate -lt 100) -or ($candidate -gt 1000000)) {
                    Set-Notice "Limit must be between 100 and 1000000." "Yellow"
                    continue
                }
                $limit = $candidate
                break
            }
            continue
        }
        if ($choice -match '^(s|save)$') {
            if (-not $changed) {
                Set-Notice "No changes to save." "Yellow"
                return "stay"
            }
            $payload = [ordered]@{}
            if ($online -ne $origOnline) { $payload["online"] = $online }
            if ($overseas -ne $origOverseas) { $payload["overseas"] = $overseas }
            if ($atm -ne $origAtm) { $payload["atm"] = $atm }
            if ($limit -ne $origLimit) { $payload["perTransactionLimit"] = $limit }
            $body = $payload | ConvertTo-Json -Compress
            $result = Invoke-Api -Method Put -Url "$BackendBase/cards/$([uri]::EscapeDataString($CardId))/controls" -Body $body -CustomerId $UserId
            if ($null -eq $result.StatusCode) {
                Set-Notice "Could not reach backend at $BackendBase." "Red"
                continue
            }
            if ($result.StatusCode -eq 202) {
                Set-Notice "Control changes accepted (pending - will apply shortly)."
                return "reload"
            }
            if ($result.StatusCode -eq 409) {
                Set-Notice "A previous change is still pending for this card - please try again later." "Yellow"
                return "done"
            }
            if ($result.StatusCode -eq 408) {
                Set-Notice "Request timed out - couldn't confirm the control changes. Please try again." "Yellow"
                return "reload"
            }
            if ($result.StatusCode -eq 404) {
                Set-Notice "Card '$CardId' not found." "Yellow"
                return "done"
            }
            Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
            continue
        }
        if ($choice -match '^(c|cancel)$') { return "stay" }
        Set-Notice "Invalid option." "Yellow"
    }
}

function New-VirtualCard {
    param(
        [string] $UserId,
        [string] $ParentCardId
    )
    Clear-Screen
    Write-Host "Requesting virtual card..."
    $body = (@{ parentCardId = $ParentCardId } | ConvertTo-Json -Compress)
    $url = "$BackendBase/user/$([uri]::EscapeDataString($UserId))/virtual-card"
    $result = Invoke-Api -Method Post -Url $url -Body $body
    if ($null -eq $result.StatusCode) {
        Set-Notice "Could not reach backend at $BackendBase." "Red"
        return "stay"
    }
    if ($result.StatusCode -eq 201 -or $result.StatusCode -eq 200) {
        $virtualCard = $result.Content | ConvertFrom-Json
        Start-Screen
        Write-Host "Virtual card created"
        Write-Host "  Card number:     $($virtualCard.cardId)"
        Write-Host "  Cardholder name: $($virtualCard.cardholderName)"
        Write-Host "  Expiry:          $($virtualCard.expiry)"
        Write-Host "  CVV:             $($virtualCard.cvv)"
        Write-Host "  Parent card:     $($virtualCard.parentCard)"
        Write-Host ""
        Read-Host "Press Enter to go back to the card list" | Out-Null
        return "created"
    }
    if ($result.StatusCode -eq 408) {
        Set-Notice "Request timed out - couldn't confirm the virtual card. Please try again." "Yellow"
        return "stay"
    }
    if ($result.StatusCode -eq 404) {
        Set-Notice "Could not request a virtual card - user or parent card not found." "Yellow"
        return "stay"
    }
    if ($result.StatusCode -eq 400) {
        Set-Notice "Invalid virtual card request." "Yellow"
        return "stay"
    }
    Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
    return "stay"
}

function Set-CardLock {
    param(
        [string] $CardId,
        [string] $Operation,
        [string] $UserId
    )
    $label = "Lock"
    if ($Operation -eq "unlock") { $label = "Unlock" }
    $result = Invoke-Api -Method Post -Url "$BackendBase/cards/$([uri]::EscapeDataString($CardId))/$Operation" -CustomerId $UserId
    if ($null -eq $result.StatusCode) {
        Set-Notice "Could not reach backend at $BackendBase." "Red"
        return $false
    }
    if ($result.StatusCode -eq 202) {
        Set-Notice "$label request accepted (pending - will apply shortly)."
        return $true
    }
    if ($result.StatusCode -eq 409) {
        Set-Notice "A previous change is still pending for this card - please try again later." "Yellow"
        return $true
    }
    if ($result.StatusCode -eq 408) {
        Set-Notice "Request timed out - couldn't confirm the $($Operation). Please try again." "Yellow"
        return $true
    }
    if ($result.StatusCode -eq 404) {
        Set-Notice "Card '$CardId' not found." "Yellow"
        return $true
    }
    Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
    return $false
}

function New-TestUser {
    Clear-Screen
    Write-Host "Creating test user..."
    $result = Invoke-Api -Method Post -Url "$BackendBase/test/user"
    if ($null -eq $result.StatusCode) {
        Set-Notice "Could not reach backend at $BackendBase." "Red"
        return
    }
    if ($result.StatusCode -eq 408) {
        Set-Notice "Request timed out - couldn't confirm the user was created. Please try again." "Yellow"
        return
    }
    if ($result.StatusCode -ne 200) {
        Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
        return
    }
    if ($result.Content -match ':\s*(\S+)\s*$') {
        $userId = $Matches[1]
        $lookup = Invoke-Api -Method Get -Url "$BackendBase/user/$([uri]::EscapeDataString($userId))"
        if ($lookup.StatusCode -eq 200) {
            $data = $lookup.Content | ConvertFrom-Json
            Set-Notice "New user: $(Get-UserLabel $data)"
            return
        }
    }
    Set-Notice $result.Content
}

function List-Users {
    Clear-Screen
    Write-Host "Loading users..."
    $result = Invoke-Api -Method Get -Url "$BackendBase/user"
    if ($null -eq $result.StatusCode) {
        Set-Notice "Could not reach backend at $BackendBase." "Red"
        return
    }
    if ($result.StatusCode -eq 408) {
        Set-Notice "Request timed out - please try again." "Yellow"
        return
    }
    if ($result.StatusCode -ne 200) {
        Set-Notice "Backend returned $($result.StatusCode): $($result.Content)" "Red"
        return
    }

    Start-Screen
    $users = $result.Content | ConvertFrom-Json
    if ($null -eq $users) {
        Write-Host "(no users yet)"
        Write-Host ""
        Read-Host "Press Enter to go back" | Out-Null
        return
    }
    $users = @($users)
    if ($users.Count -eq 0) {
        Write-Host "(no users yet)"
        Write-Host ""
        Read-Host "Press Enter to go back" | Out-Null
        return
    }
    Write-Host "Users ($($users.Count)):"
    foreach ($user in $users) {
        $name = $user.username
        if ([string]::IsNullOrWhiteSpace($name)) { $name = "(no username)" }
        Write-Host "  $($user.userId)  $name"
    }
    Write-Host ""
    Read-Host "Press Enter to go back" | Out-Null
}

$script:Notice = $null
$script:NoticeColor = "White"
$keepGoing = $true
while ($keepGoing) {
    Start-Screen
    Write-Host "=== WC Bank Console ==="
    Write-Host "  [1] View a user's cards"
    Write-Host "  [2] Create test user"
    Write-Host "  [3] List users"
    Write-Host "  [4] Clear screen"
    Write-Host "  [0] Quit"
    $choice = Read-Host "Choose an option"
    if ($null -eq $choice) { break }
    switch ($choice.Trim()) {
        "1" { Show-UserCards }
        "2" { New-TestUser }
        "3" { List-Users }
        "4" { }
        "0" { $keepGoing = $false }
        default { Set-Notice "Invalid option." "Yellow" }
    }
}
Clear-Screen
Write-Host "Bye."
