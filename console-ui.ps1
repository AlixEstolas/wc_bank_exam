$BackendBase = "http://localhost:8089"
$CmsBase     = "http://localhost:8067"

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
    if ($result.StatusCode -eq 404) {
        Write-Host "User '$userId' not found." -ForegroundColor Yellow
        return
    }
    if ($result.StatusCode -ne 200) {
        Write-Host "Backend returned $($result.StatusCode): $($result.Content)" -ForegroundColor Red
        return
    }

    $data = $result.Content | ConvertFrom-Json
    $cards = @($data.ownedCards)
    Write-Host "User: $(Get-UserLabel $data)"
    if ($cards.Count -eq 0) {
        Write-Host "  (no cards owned)"
    } else {
        Write-Host "Cards owned ($($cards.Count)):"
        foreach ($card in $cards) {
            Write-Host "  - $card"
        }
    }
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

function New-TestCard {
    $result = Invoke-Api -Method Post -Url "$CmsBase/cms/card/createTestCard"
    if ($null -eq $result.StatusCode) {
        Write-Host "Could not reach CMS at $CmsBase." -ForegroundColor Red
        return
    }
    if ($result.StatusCode -ne 200) {
        Write-Host "CMS returned $($result.StatusCode): $($result.Content)" -ForegroundColor Red
        return
    }
    Write-Host "Card created: $($result.Content)"
}

$keepGoing = $true
while ($keepGoing) {
    Write-Host ""
    Write-Host "=== WC Bank Console ==="
    Write-Host "  [1] View a user's cards"
    Write-Host "  [2] Create test user"
    Write-Host "  [3] Create test card"
    Write-Host "  [4] List users"
    Write-Host "  [5] Clear screen"
    Write-Host "  [0] Quit"
    $choice = Read-Host "Choose an option"
    if ($null -eq $choice) { break }
    switch ($choice.Trim()) {
        "1" { Show-UserCards }
        "2" { New-TestUser }
        "3" { New-TestCard }
        "4" { List-Users }
        "5" { Clear-Host }
        "0" { $keepGoing = $false }
        default { Write-Host "Invalid option." -ForegroundColor Yellow }
    }
}
Write-Host "Bye."
