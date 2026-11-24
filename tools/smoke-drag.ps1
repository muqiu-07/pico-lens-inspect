Add-Type -AssemblyName System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public class SIDrag {
  [DllImport("shcore.dll")] public static extern int SetProcessDpiAwareness(int v);
  [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
  [DllImport("user32.dll")] public static extern bool BringWindowToTop(IntPtr h);
  [DllImport("user32.dll")] public static extern bool ShowWindowAsync(IntPtr h, int cmd);
  [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint p);
  [DllImport("user32.dll")] public static extern uint GetCurrentThreadId();
  [DllImport("user32.dll")] public static extern bool AttachThreadInput(uint f, uint t, bool a);
  [DllImport("user32.dll")] public static extern uint SendInput(uint n, INPUT[] p, int cb);
  [StructLayout(LayoutKind.Sequential)] public struct INPUT { public uint type; public MOUSEINPUT mi; }
  [StructLayout(LayoutKind.Sequential)] public struct MOUSEINPUT {
    public int dx; public int dy; public uint mouseData; public uint dwFlags; public uint time; public UIntPtr dwExtraInfo;
  }
}
"@
[void][SIDrag]::SetProcessDpiAwareness(2)

$emuProc = Get-Process qemu-system-x86_64 -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $emuProc) { Write-Error "Emulator not running"; exit 1 }
$emu = $emuProc.MainWindowHandle

# Max focus force: attach thread + show + bring + foreground
$fg = [SIDrag]::SetForegroundWindow($emu)  # placeholder - need GetForegroundWindow... let's do direct
[void][SIDrag]::ShowWindowAsync($emu, 9)   # SW_RESTORE
[void][SIDrag]::BringWindowToTop($emu)
# Try attach trick
$emuPid = 0; [void][SIDrag]::GetWindowThreadProcessId($emu, [ref]$emuPid)
$myTid = [SIDrag]::GetCurrentThreadId()
[void][SIDrag]::AttachThreadInput($myTid, $emuPid, $true)
[void][SIDrag]::SetForegroundWindow($emu)
[void][SIDrag]::AttachThreadInput($myTid, $emuPid, $false)
Start-Sleep -Milliseconds 400

$input1 = New-Object SIDrag+INPUT
$input1.type = 0
$size = [System.Runtime.InteropServices.Marshal]::SizeOf([type]'SIDrag+INPUT')

function DoDrag([int]$x1, [int]$y1, [int]$x2, [int]$y2, [int]$steps, [int]$down, [int]$up) {
  [void][SIDrag]::SetCursorPos($x1, $y1); Start-Sleep -Milliseconds 200
  $input1.mi.dwFlags = $down; [void][SIDrag]::SendInput(1, [SIDrag+INPUT[]]@($input1), $size)
  for ($i = 1; $i -le $steps; $i++) {
    $x = [int]($x1 + ($x2 - $x1) * $i / $steps)
    $y = [int]($y1 + ($y2 - $y1) * $i / $steps)
    [void][SIDrag]::SetCursorPos($x, $y)
    $input1.mi.dwFlags = 1; [void][SIDrag]::SendInput(1, [SIDrag+INPUT[]]@($input1), $size)
    Start-Sleep -Milliseconds 8
  }
  Start-Sleep -Milliseconds 80
  $input1.mi.dwFlags = $up; [void][SIDrag]::SendInput(1, [SIDrag+INPUT[]]@($input1), $size)
}

$X1 = [int]$args[0]; $Y1 = [int]$args[1]; $X2 = [int]$args[2]; $Y2 = [int]$args[3]; $Steps = [int]$args[4]
$Btn = [string]$args[5]
if ($Btn -eq 'R') { DoDrag $X1 $Y1 $X2 $Y2 $Steps 8 16 } else { DoDrag $X1 $Y1 $X2 $Y2 $Steps 2 4 }
