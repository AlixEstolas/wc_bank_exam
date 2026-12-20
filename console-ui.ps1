$BackendBase = "http://localhost:8089"

function Invoke-Api {
    param(
        [string] $Method,
        [string] $Url
    )
    try {
        $response = Invoke-WebRequest -Uri $Url -Method $Method -UseBasicParsing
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
    Write-Host "  Online limit:          $($card.onlineTransactionLimit)"
    Write-Host "  Overseas limit:        $($card.overseasTransactionLimit)"
    Write-Host "  ATM limit:             $($card.atmTransactionLimit)"

    $operation = "lock"
    $prompt = "Lock this card? (y/N)"
    if ($card.lock -eq $true) {
        $operation = "unlock"
        $prompt = "Unlock this card? (y/N)"
    }

    while ($true) {
        $action = Read-Host $prompt
        if ($null -eq $action) { return }
        $action = $action.Trim()
        if ($action -match '^(y|yes)$') {
            if (Set-CardLock -CardId $CardId -Operation $operation) { return }
            continue
        }
        if ($action -match '^(n|no)?$') { return }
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
