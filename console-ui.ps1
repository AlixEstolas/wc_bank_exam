$BackendBase = "http://localhost:8089"

function Invoke-Api {
    param(
        [string] $Method,
        [string] $Url,
        [string] $Body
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
        $response = Invoke-WebRequest @request
        return [pscustomobject]@{
            StatusCode = [int]$response.StatusCode
            Content    = $response.Content
        }
    } catch {
        $statusCode = $null
        if ($null -ne $_.Exception.Response) {
            try { $statusCode = [int]$_.Exception.Response.StatusCode } catch { $statusCode = $null }
        }
        return [pscustomobject]@{
            StatusCode = $statusCode
            Content    = $_.Exception.Message
        }
    }
}

function Show-UserCards {
    while ($true) {
        $userId = Read-Host "Enter user ID"
        if ($null -eq $userId) { return }
        $userId = $userId.Trim()
        if ([string]::IsNullOrWhiteSpace($userId)) {
            Write-Host "No user ID entered." -ForegroundColor Yellow
            return
        }

        $url = "$BackendBase/user/$([uri]::EscapeDataString($userId))"
        $result = Invoke-Api -Method Get -Url $url

        if ($null -eq $result.StatusCode) {
            Write-Host "Could not reach backend at $BackendBase." -ForegroundColor Red
            return
        }
        if ($result.StatusCode -eq 408) {
            Write-Host "Request timed out - please try again." -ForegroundColor Yellow
            continue
        }
        if ($result.StatusCode -eq 404) {
            Write-Host "User '$userId' not found." -ForegroundColor Yellow
            return
        }
        if ($result.StatusCode -ne 200) {
            Write-Host "Backend returned $($result.StatusCode): $($result.Content)" -ForegroundColor Red
            return
        }
        break
    }

    $data = $result.Content | ConvertFrom-Json
    $cards = @($data.ownedCards)
    Write-Host "User: $(Get-UserLabel $data)"
    if ($cards.Count -eq 0) {
        Write-Host "  (no cards owned)"
        return
    }
    Write-Host "Cards owned ($($cards.Count)):"
    for ($i = 0; $i -lt $cards.Count; $i++) {
        Write-Host "  $($i + 1). $($cards[$i])"
    }

    while ($true) {
        $pick = Read-Host "Select a card (1-$($cards.Count), blank to go back)"
        if ($null -eq $pick) { return }
        $pick = $pick.Trim()
        if ([string]::IsNullOrWhiteSpace($pick)) { return }
        $index = 0
        if (-not [int]::TryParse($pick, [ref]$index) -or $index -lt 1 -or $index -gt $cards.Count) {
            Write-Host "Invalid selection." -ForegroundColor Yellow
            continue
        }
        Show-CardPage -CardId $cards[$index - 1]
    }
}

function Show-CardPage {
    param([string] $CardId)
    $result = Invoke-Api -Method Get -Url "$BackendBase/cards/$([uri]::EscapeDataString($CardId))"
    if ($null -eq $result.StatusCode) {
        Write-Host "Could not reach backend at $BackendBase." -ForegroundColor Red
        return
    }
    if ($result.StatusCode -eq 408) {
        Write-Host "Request timed out - please try again." -ForegroundColor Yellow
        return
    }
    if ($result.StatusCode -eq 404) {
        Write-Host "Card '$CardId' not found." -ForegroundColor Yellow
        return
    }
    if ($result.StatusCode -ne 200) {
        Write-Host "Backend returned $($result.StatusCode): $($result.Content)" -ForegroundColor Red
        return
    }
    if ([string]::IsNullOrWhiteSpace($result.Content)) {
        Write-Host "Card '$CardId' not found." -ForegroundColor Yellow
        return
    }

    $card = $result.Content | ConvertFrom-Json
    Write-Host ""
    Write-Host "Card $($card.cardId)"
    Write-Host "  Locked:                $($card.lock)"
    Write-Host "  Online:                $($card.online)"
    Write-Host "  Overseas:              $($card.overseas)"
    Write-Host "  ATM:                   $($card.atm)"
    Write-Host "  Per-transaction limit: $($card.perTransactionLimit)"

    $operation = "lock"
    $label = "Lock"
    if ($card.lock -eq $true) {
        $operation = "unlock"
        $label = "Unlock"
    }

    while ($true) {
        Write-Host ""
        Write-Host "  [e] Edit controls"
        Write-Host "  [l] $label this card"
        Write-Host "  [b] Back"
        $action = Read-Host "Choose an action"
        if ($null -eq $action) { return }
        $action = $action.Trim()
        if ($action -match '^(e|edit)$') {
            if (Show-ControlsEditor -Card $card -CardId $CardId) { return }
            continue
        }
        if ($action -match '^(l|lock|unlock)$') {
            if (Set-CardLock -CardId $CardId -Operation $operation) { return }
            continue
        }
        if ($action -match '^(b|back)?$') { return }
        Write-Host "Invalid option." -ForegroundColor Yellow
    }
}

function Show-ControlsEditor {
    param(
        $Card,
        [string] $CardId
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
        Write-Host ""
        Write-Host "Edit controls - card $CardId"
        Write-Host "  Online:                $online"
        Write-Host "  Overseas:              $overseas"
        Write-Host "  ATM:                   $atm"
        Write-Host "  Per-transaction limit: $limitText"
        Write-Host "  [o] Toggle Online"
        Write-Host "  [v] Toggle Overseas"
        Write-Host "  [a] Toggle ATM"
        Write-Host "  [l] Set per-transaction limit"
        Write-Host "  [s] Save changes"
        Write-Host "  [c] Cancel"
        $choice = Read-Host "Choose an option"
        if ($null -eq $choice) { return $false }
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
                $entry = Read-Host "New per-transaction limit (blank to keep)"
                if ($null -eq $entry) { break }
                $entry = $entry.Trim()
                if ([string]::IsNullOrWhiteSpace($entry)) { break }
                if ($entry -match '^\d+(\.\d+)?$') {
                    $limit = [decimal]::Parse($entry, $invariant)
                    break
                }
                Write-Host "Invalid amount. Enter a non-negative number." -ForegroundColor Yellow
            }
            continue
        }
        if ($choice -match '^(s|save)$') {
            if (-not $changed) {
                Write-Host "No changes to save." -ForegroundColor Yellow
                return $false
            }
            $payload = [ordered]@{
                online              = $online
                overseas            = $overseas
                atm                 = $atm
                perTransactionLimit = $limit
            }
            $body = $payload | ConvertTo-Json -Compress
            $result = Invoke-Api -Method Put -Url "$BackendBase/cards/$([uri]::EscapeDataString($CardId))/controls" -Body $body
            if ($null -eq $result.StatusCode) {
                Write-Host "Could not reach backend at $BackendBase." -ForegroundColor Red
                continue
            }
            if ($result.StatusCode -eq 202) {
                Write-Host "Control changes accepted (pending - will apply shortly)."
                return $true
            }
            if ($result.StatusCode -eq 409) {
                Write-Host "A previous change is still pending for this card - please try again later." -ForegroundColor Yellow
                return $true
            }
            if ($result.StatusCode -eq 408) {
                Write-Host "Request timed out - couldn't confirm the control changes. Please try again." -ForegroundColor Yellow
                continue
            }
            Write-Host "Backend returned $($result.StatusCode): $($result.Content)" -ForegroundColor Red
            continue
        }
        if ($choice -match '^(c|cancel)$') { return $false }
        Write-Host "Invalid option." -ForegroundColor Yellow
    }
}

function Set-CardLock {
    param(
        [string] $CardId,
        [string] $Operation
    )
    $label = "Lock"
    if ($Operation -eq "unlock") { $label = "Unlock" }
    $result = Invoke-Api -Method Post -Url "$BackendBase/cards/$([uri]::EscapeDataString($CardId))/$Operation"
    if ($null -eq $result.StatusCode) {
        Write-Host "Could not reach backend at $BackendBase." -ForegroundColor Red
        return $false
    }
    if ($result.StatusCode -eq 202) {
        Write-Host "$label request accepted (pending - will apply shortly)."
        return $true
    }
    if ($result.StatusCode -eq 409) {
        Write-Host "A previous change is still pending for this card - please try again later." -ForegroundColor Yellow
        return $true
    }
    if ($result.StatusCode -eq 408) {
        Write-Host "Request timed out - couldn't confirm the $($Operation). Please try again." -ForegroundColor Yellow
        return $false
    }
    Write-Host "Backend returned $($result.StatusCode): $($result.Content)" -ForegroundColor Red
    return $false
}

function Clear-Screen {
    try { Clear-Host -ErrorAction Stop } catch { }
}

function Get-UserLabel {
    param($Data)
    if ([string]::IsNullOrWhiteSpace($Data.username)) {
        return "$($Data.userId)"
    }
    return "$($Data.username) ($($Data.userId))"
}

function New-TestUser {
    $result = Invoke-Api -Method Post -Url "$BackendBase/test/user"
    if ($null -eq $result.StatusCode) {
        Write-Host "Could not reach backend at $BackendBase." -ForegroundColor Red
        return
    }
    if ($result.StatusCode -eq 408) {
        Write-Host "Request timed out - couldn't confirm the user was created. Please try again." -ForegroundColor Yellow
        return
    }
    if ($result.StatusCode -ne 200) {
        Write-Host "Backend returned $($result.StatusCode): $($result.Content)" -ForegroundColor Red
        return
    }
    if ($result.Content -match ':\s*(\S+)\s*$') {
        $userId = $Matches[1]
        $lookup = Invoke-Api -Method Get -Url "$BackendBase/user/$([uri]::EscapeDataString($userId))"
        if ($lookup.StatusCode -eq 200) {
            $data = $lookup.Content | ConvertFrom-Json
            Write-Host "New user: $(Get-UserLabel $data)"
            return
        }
    }
    Write-Host $result.Content
}

function List-Users {
    $result = Invoke-Api -Method Get -Url "$BackendBase/user"
    if ($null -eq $result.StatusCode) {
        Write-Host "Could not reach backend at $BackendBase." -ForegroundColor Red
        return
    }
    if ($result.StatusCode -eq 408) {
        Write-Host "Request timed out - please try again." -ForegroundColor Yellow
        return
    }
    if ($result.StatusCode -ne 200) {
        Write-Host "Backend returned $($result.StatusCode): $($result.Content)" -ForegroundColor Red
        return
    }

    $users = $result.Content | ConvertFrom-Json
    if ($null -eq $users) {
        Write-Host "(no users yet)"
        return
    }
    $users = @($users)
    if ($users.Count -eq 0) {
        Write-Host "(no users yet)"
        return
    }
    Write-Host "Users ($($users.Count)):"
    foreach ($user in $users) {
        $name = $user.username
        if ([string]::IsNullOrWhiteSpace($name)) { $name = "(no username)" }
        Write-Host "  $($user.userId)  $name"
    }
}

$keepGoing = $true
Clear-Screen
while ($keepGoing) {
    Write-Host ""
    Write-Host "=== WC Bank Console ==="
    Write-Host "  [1] View a user's cards"
    Write-Host "  [2] Create test user"
    Write-Host "  [3] List users"
    Write-Host "  [4] Clear screen"
    Write-Host "  [0] Quit"
    $choice = Read-Host "Choose an option"
    if ($null -eq $choice) { break }
    switch ($choice.Trim()) {
        "1" { Clear-Screen; Show-UserCards }
        "2" { Clear-Screen; New-TestUser }
        "3" { Clear-Screen; List-Users }
        "4" { Clear-Screen }
        "0" { $keepGoing = $false }
        default { Write-Host "Invalid option." -ForegroundColor Yellow }
    }
}
Write-Host "Bye."
