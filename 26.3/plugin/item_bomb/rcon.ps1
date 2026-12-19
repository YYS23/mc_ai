param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$Cmd
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

$password = ((Get-Content -LiteralPath (Join-Path $root "server.properties") |
        Where-Object { $_ -like "rcon.password=*" }) -split "=", 2)[1].Trim()

$client = New-Object System.Net.Sockets.TcpClient
$client.Connect("127.0.0.1", 25575)
$stream = $client.GetStream()
$writer = New-Object System.IO.BinaryWriter($stream)
$reader = New-Object System.IO.BinaryReader($stream)

function Send-Packet {
    param([int]$Id, [int]$Type, [string]$Body)
    # 整个包一次性写出：服务端要求单次 read 就读到完整包
    $bodyBytes = [System.Text.Encoding]::UTF8.GetBytes($Body)
    $packet = New-Object byte[] ($bodyBytes.Length + 14)
    [BitConverter]::GetBytes([int]($bodyBytes.Length + 10)).CopyTo($packet, 0)
    [BitConverter]::GetBytes([int]$Id).CopyTo($packet, 4)
    [BitConverter]::GetBytes([int]$Type).CopyTo($packet, 8)
    $bodyBytes.CopyTo($packet, 12)
    $stream.Write($packet, 0, $packet.Length)
    $stream.Flush()
}

function Read-Packet {
    $length = $reader.ReadInt32()
    $id = $reader.ReadInt32()
    $type = $reader.ReadInt32()
    $bodyLength = [Math]::Max(0, $length - 10)
    $bytes = $reader.ReadBytes($bodyLength)
    # 消费包尾的 2 个 0 字节
    $reader.ReadBytes(2) | Out-Null
    [pscustomobject]@{
        Id   = $id
        Type = $type
        Body = [System.Text.Encoding]::UTF8.GetString($bytes)
    }
}

Send-Packet -Id 1 -Type 3 -Body $password
$auth = Read-Packet
if ($auth.Id -eq -1) { throw "RCON 认证失败" }

Send-Packet -Id 2 -Type 2 -Body $Cmd
$response = Read-Packet
$client.Close()
Write-Output $response.Body
