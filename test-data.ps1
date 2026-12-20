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

function New-TestUsers {
    $count = 0
    while ($true) {
        Start-Screen
        Write-Host "=== Create test users ==="
        $countText = Read-Host "How many users to create? (blank to go back)"
        if ($null -eq $countText) { return }
        $countText = $countText.Trim()
        if ([string]::IsNullOrWhiteSpace($countText)) { return }
        $parsed = 0
        if ([int]::TryParse($countText, [ref]$parsed) -and $parsed -ge 1) {
            $count = $parsed
            break
        }
        Set-Notice "Invalid number." "Yellow"
    }

    $created = @()
    $failure = $null
    for ($i = 1; $i -le $count; $i++) {
        Clear-Screen
        Write-Host "Creating user $i of $count..."
        $result = Invoke-Api -Method Post -Url "$BackendBase/test/user"
        if ($null -eq $result.StatusCode) {
            $failure = "Could not reach backend at $BackendBase."
            break
        }
        if ($result.StatusCode -eq 408) {
            $failure = "Request timed out - couldn't confirm the user was created."
            break
        }
        if ($result.StatusCode -ne 200) {
            $failure = "Backend returned $($result.StatusCode): $($result.Content)"
            break
        }
        $label = [string]$result.Content
        if ($result.Content -match ':\s*(\S+)\s*$') {
            $userId = $Matches[1]
            $lookup = Invoke-Api -Method Get -Url "$BackendBase/user/$([uri]::EscapeDataString($userId))" -CustomerId $userId
            if ($lookup.StatusCode -eq 200 -and -not [string]::IsNullOrWhiteSpace($lookup.Content)) {
                $label = Get-UserLabel ($lookup.Content | ConvertFrom-Json)
            } else {
                $label = $userId
            }
        }
        $created += $label
    }

    Start-Screen
    if ($null -ne $failure) {
        Write-Host "Created $($created.Count) of $($count) users, then: $failure" -ForegroundColor Yellow
    } else {
        Write-Host "Created $($created.Count) user(s):"
    }
    foreach ($label in $created) {
        Write-Host "  $label"
    }
    Write-Host ""
    Read-Host "Press Enter to go back" | Out-Null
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
    Write-Host "=== WC Bank Test Data ==="
    Write-Host "  [1] Create users"
    Write-Host "  [2] List users"
    Write-Host "  [0] Quit"
    $choice = Read-Host "Choose an option"
    if ($null -eq $choice) { break }
    switch ($choice.Trim()) {
        "1" { New-TestUsers }
        "2" { List-Users }
        "0" { $keepGoing = $false }
        default { Set-Notice "Invalid option." "Yellow" }
    }
}
Clear-Screen
Write-Host "Bye."
