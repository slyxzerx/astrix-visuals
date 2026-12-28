param([long]$Seek = -1, [int]$ParentId = 0)
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Await($op, $type) { $task = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $task.Wait(3000) | Out-Null; $task.Result }
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$manager = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
$last = ''; $art = ''; $count = 0
while ($true) {
    if ($ParentId -gt 0 -and -not (Get-Process -Id $ParentId -ErrorAction SilentlyContinue)) { break }
    $session = $manager.GetSessions() | Where-Object { $_.SourceAppUserModelId -match 'Spotify' } | Select-Object -First 1
    if ($session) {
        if ($Seek -ge 0) { $null = Await ($session.TryChangePlaybackPositionAsync($Seek)) ([bool]); break }
        $media = Await ($session.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
        $time = $session.GetTimelineProperties()
        $playing = if ([string]$session.GetPlaybackInfo().PlaybackStatus -eq 'Playing') { 1 } else { 0 }
        $name = "$($media.Artist) - $($media.Title)" -replace "`t", ' '
        if ($name -ne $last -and $media.Thumbnail) {
            try {
                $stream = Await ($media.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
                $count = ($count + 1) % 4
                $art = Join-Path $env:TEMP "astrix-cover-$count.img"
                $file = [System.IO.File]::Create($art)
                $method = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead', [type[]]@([Windows.Storage.Streams.IInputStream]))
                $method.Invoke($null, @($stream)).CopyTo($file)
                $file.Close()
                $last = $name
            } catch { $art = ''; [Console]::Error.WriteLine("cover: $_") }
        }
        $position = $time.Position.TotalSeconds
        if ($playing) { $position += ([DateTimeOffset]::Now - $time.LastUpdatedTime).TotalSeconds }
        $inv = [Globalization.CultureInfo]::InvariantCulture
        [Console]::WriteLine("$name`t$($position.ToString($inv))`t$($time.EndTime.TotalSeconds.ToString($inv))`t$playing`t$art")
    } elseif ($Seek -ge 0) { break }
    Start-Sleep -Seconds 1
}
