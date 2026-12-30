param([long]$Seek = -1, [int]$ParentId = 0, [double]$Volume = 0)
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Await($op, $type) { $task = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $task.Wait(3000) | Out-Null; $task.Result }
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$manager = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
function Get-Player {
    $current = $manager.GetCurrentSession()
    if ($current -and [string]$current.GetPlaybackInfo().PlaybackStatus -eq 'Playing') { return $current }
    $other = $manager.GetSessions() | Where-Object { [string]$_.GetPlaybackInfo().PlaybackStatus -eq 'Playing' } | Select-Object -First 1
    if ($other) { return $other }
    return $current
}
if ($Volume -ne 0) {
Add-Type -TypeDefinition @"
using System;
using System.Diagnostics;
using System.Runtime.InteropServices;
[ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] class DeviceEnumerator {}
[Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IEnumerator { int Skip(); [PreserveSig] int GetDefault(int flow, int role, out IDevice device); }
[Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IDevice { [PreserveSig] int Activate(ref Guid id, int context, IntPtr args, [MarshalAs(UnmanagedType.IUnknown)] out object result); }
[Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IManager { int Skip1(); int Skip2(); [PreserveSig] int GetSessions(out ISessions sessions); }
[Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface ISessions { [PreserveSig] int GetCount(out int count); [PreserveSig] int Get(int index, out ISession session); }
[Guid("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface ISession { int S1(); int S2(); int S3(); int S4(); int S5(); int S6(); int S7(); int S8(); int S9(); int S10(); int S11(); [PreserveSig] int GetProcessId(out uint id); }
[Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
interface IVolume { [PreserveSig] int Set(float level, ref Guid context); [PreserveSig] int Get(out float level); }
public static class AppVolume {
    public static void Change(string app, float step) {
        IDevice device; ((IEnumerator)new DeviceEnumerator()).GetDefault(0, 1, out device);
        Guid id = typeof(IManager).GUID; object found; device.Activate(ref id, 23, IntPtr.Zero, out found);
        ISessions sessions; ((IManager)found).GetSessions(out sessions);
        int count; sessions.GetCount(out count);
        app = app.ToLowerInvariant();
        bool firefox = app.Length == 16 && System.Text.RegularExpressions.Regex.IsMatch(app, "^[0-9a-f]+`$");
        for (int i = 0; i < count; i++) {
            ISession session; sessions.Get(i, out session);
            uint pid; session.GetProcessId(out pid);
            if (pid == 0) continue;
            try {
                string name = Process.GetProcessById((int)pid).ProcessName.ToLowerInvariant();
                if (!app.Contains(name) && !(firefox && name == "firefox")) continue;
                var volume = (IVolume)session; float level; volume.Get(out level);
                Guid none = Guid.Empty;
                volume.Set(Math.Max(0f, Math.Min(1f, level + step)), ref none);
            } catch (ArgumentException) { }
        }
    }
}
"@
    $player = Get-Player
    if ($player) { [AppVolume]::Change($player.SourceAppUserModelId, [float]$Volume) }
    exit
}
$last = ''; $art = ''; $count = 0
while ($true) {
    if ($ParentId -gt 0 -and -not (Get-Process -Id $ParentId -ErrorAction SilentlyContinue)) { break }
    $session = Get-Player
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
    else { [Console]::WriteLine("`t0`t0`t0`t") }
    Start-Sleep -Seconds 1
}
