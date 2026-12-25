$ErrorActionPreference = 'Stop';
Add-Type -AssemblyName System.Runtime.WindowsRuntime, System.Drawing;
$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime];
$null = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime];
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0];
$asStream = ([System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsStreamForRead' -and $_.GetParameters().Count -eq 1 })[0];
function Wait-For($operation, $type) { $task = $asTask.MakeGenericMethod($type).Invoke($null, @($operation)); $null = $task.Wait(5000); $task.Result };
function Pack($text) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes([string]$text)) };
function Send($text) { [Console]::Out.WriteLine($text); [Console]::Out.Flush() };
function Get-Cover($reference) {
if (-not $reference) { return '' };
$source = $asStream.Invoke($null, @((Wait-For ($reference.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType]))));
$image = [System.Drawing.Image]::FromStream($source);
$small = New-Object System.Drawing.Bitmap 64, 64;
$graphics = [System.Drawing.Graphics]::FromImage($small);
$graphics.InterpolationMode = 'HighQualityBicubic';
$side = [Math]::Min($image.Width, $image.Height);
$from = New-Object System.Drawing.Rectangle ([int](($image.Width - $side) / 2)), ([int](($image.Height - $side) / 2)), $side, $side;
$to = New-Object System.Drawing.Rectangle 0, 0, 64, 64;
$graphics.DrawImage($image, $to, $from, [System.Drawing.GraphicsUnit]::Pixel);
$out = New-Object System.IO.MemoryStream;
$small.Save($out, [System.Drawing.Imaging.ImageFormat]::Png);
$graphics.Dispose(); $small.Dispose(); $image.Dispose(); $source.Dispose();
[Convert]::ToBase64String($out.ToArray())
};
$manager = Wait-For ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]);
$last = ''; $cover = ''; $rounds = 0;
while (Get-Process -Id SPIEL -ErrorAction SilentlyContinue) {
$name = '';
try {
$playing = @(@($manager.GetCurrentSession()) + @($manager.GetSessions()) | Where-Object { $_ -and [string]$_.GetPlaybackInfo().PlaybackStatus -eq 'Playing' });
if ($playing.Count -gt 0) {
$info = Wait-For ($playing[0].TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]);
$name = (Pack $info.Title) + ':' + (Pack $info.Artist);
$time = $playing[0].GetTimelineProperties();
$at = $time.Position.TotalMilliseconds;
$age = ([DateTimeOffset]::UtcNow - $time.LastUpdatedTime).TotalMilliseconds;
if ($age -gt 0 -and $age -lt 3600000) { $at += $age };
Send ('S:' + $name + ':' + [long]$at + ':' + [long]($time.EndTime - $time.StartTime).TotalMilliseconds);
if ($name -ne $last) { $rounds = 0; $cover = '-' };
if ($rounds -lt 6) {
$new = '';
try { $new = Get-Cover $info.Thumbnail } catch { $new = '' };
if ($new -ne $cover) { Send ('B:' + $new); $cover = $new };
};
$rounds++;
}
} catch { $name = '' };
if ($name -eq '' -and $last -ne '') { Send '-' };
$last = $name;
Start-Sleep -Milliseconds 1000;
}
