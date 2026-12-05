$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'

function Request([string]$method, [string]$path, [object]$body = $null) {
    $requestOptions = @{ Method = $method; Uri = "$base$path" }
    if ($null -ne $body) {
        $requestOptions.ContentType = 'application/json; charset=utf-8'
        $requestOptions.Body = $body | ConvertTo-Json -Compress -Depth 10
    }
    return Invoke-RestMethod @requestOptions
}

$health = Request GET '/health'
if ($health.status -ne 'ok') { throw 'Gateway health check failed' }

$unique = [guid]::NewGuid().ToString('N').Substring(0, 8)
$created = Request POST '/api/equipment' @{ name = "Микроскоп-$unique"; category = 'Оптика' }
if ($created.id -le 0) { throw 'Create equipment failed' }

$read = Request GET "/api/equipment/$($created.id)"
if ($read.name -ne $created.name) { throw 'Read equipment failed' }

$updated = Request PUT "/api/equipment/$($created.id)" @{ name = "Микроскоп-обновлён-$unique"; category = 'Оптика'; available = $true }
if ($updated.name -ne "Микроскоп-обновлён-$unique") { throw 'Update equipment failed' }

$booking = Request POST '/api/reservations' @{ equipmentId = $created.id; borrower = "Студент-$unique" }
if ($booking.id -le 0) { throw 'Create reservation failed' }

$events = Request GET '/api/events'
if (-not @($events | Where-Object { $_.detail -like "*$unique*" }).Count) { throw 'Audit event missing' }

$temporary = Request POST '/api/equipment' @{ name = "Для удаления-$unique"; category = 'Тест' }
$deleted = Request DELETE "/api/equipment/$($temporary.id)"
if ($deleted.deleted -ne $temporary.id) { throw 'Delete equipment failed' }
$bookedEquipment = Request GET "/api/equipment/$($created.id)"
if ($bookedEquipment.id -ne $booking.equipmentId) { throw 'Booked equipment is missing' }

Write-Output "Gateway: $($health.status)"
Write-Output "Equipment CRUD: create=$($created.id), read=ok, update=ok, delete=ok"
Write-Output "Reservation: id=$($booking.id), equipmentId=$($booking.equipmentId)"
Write-Output "Audit: event for $unique found"
Write-Output 'All API checks passed.'
