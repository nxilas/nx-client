$ErrorActionPreference = 'Stop';
Add-Type -AssemblyName System.Runtime.WindowsRuntime;
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime];
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0];
function Wait-For($operation, $type) { $task = $asTask.MakeGenericMethod($type).Invoke($null, @($operation)); $null = $task.Wait(5000); $task.Result };
function Pack($text) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes([string]$text)) };
$manager = Wait-For ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]);
$last = '';
while (Get-Process -Id SPIEL -ErrorAction SilentlyContinue) {
$line = ':';
try {
$playing = @(@($manager.GetCurrentSession()) + @($manager.GetSessions()) | Where-Object { $_ -and [string]$_.GetPlaybackInfo().PlaybackStatus -eq 'Playing' });
if ($playing.Count -gt 0) {
$info = Wait-For ($playing[0].TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]);
$line = (Pack $info.Title) + ':' + (Pack $info.Artist);
}
} catch { $line = ':' };
if ($line -ne $last) { [Console]::Out.WriteLine($line); [Console]::Out.Flush(); $last = $line };
Start-Sleep -Seconds 2;
}
