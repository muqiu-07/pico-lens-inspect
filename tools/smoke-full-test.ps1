# smoke-full-test.ps1 - complete state regression in a single process
param(
  [string]$Action = "state1"   # state1|state2|state3|state4|threshold|press
)

Add-Type -AssemblyName System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public class SIDrag2 {
  [DllImport("shcore.dll")] public static extern int SetProcessDpiAwareness(int v);
  [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
  [DllImport("user32.dll")] public static extern bool BringWindowToTop(IntPtr h);
  [DllImport("user32.dll")] public static extern bool ShowWindowAsync(IntPtr h, int cmd);
  [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint p);
  [DllImport("kernel32.dll")] public static extern uint GetCurrentThreadId();
  [DllImport("user32.dll")] public static extern bool AttachThreadInput(uint f, uint t, bool a);
  [DllImport("user32.dll")] public static extern uint SendInput(uint n, INPUT[] p, int cb);
  [StructLayout(LayoutKind.Sequential)] public struct INPUT { public uint type; public MOUSEINPUT mi; }
  [StructLayout(LayoutKind.Sequential)] public struct MOUSEINPUT {
    public int dx; public int dy; public uint mouseData; public uint dwFlags; public uint time; public UIntPtr dwExtraInfo;
  }
}
"@
[void][SIDrag2]::SetProcessDpiAwareness(2)

function ActivateEmu {
  $emuProc = Get-Process qemu-system-x86_64 -ErrorAction SilentlyContinue | Select-Object -First 1
  if (-not $emuProc) { Write-Error "Emulator not running"; exit 1 }
  $emu = $emuProc.MainWindowHandle
  [void][SIDrag2]::ShowWindowAsync($emu, 9)
  [void][SIDrag2]::BringWindowToTop($emu)
  $emuPid = 0; [void][SIDrag2]::GetWindowThreadProcessId($emu, [ref]$emuPid)
  $myTid = [SIDrag2]::GetCurrentThreadId()
  [void][SIDrag2]::AttachThreadInput($myTid, $emuPid, $true)
  [void][SIDrag2]::SetForegroundWindow($emu)
  [void][SIDrag2]::AttachThreadInput($myTid, $emuPid, $false)
  Start-Sleep -Milliseconds 350
  return $emu
}

$input1 = New-Object SIDrag2+INPUT
$input1.type = 0
$input1mi_size = [System.Runtime.InteropServices.Marshal]::SizeOf([type]'SIDrag2+INPUT')

function DoDrag([int]$x1, [int]$y1, [int]$x2, [int]$y2, [int]$steps, [int]$down, [int]$up) {
  [void][SIDrag2]::SetCursorPos($x1, $y1); Start-Sleep -Milliseconds 180
  $input1.mi.dwFlags = $down; [void][SIDrag2]::SendInput(1, [SIDrag2+INPUT[]]@($input1), $input1mi_size)
  for ($i = 1; $i -le $steps; $i++) {
    $x = [int]($x1 + ($x2 - $x1) * $i / $steps)
    $y = [int]($y1 + ($y2 - $y1) * $i / $steps)
    [void][SIDrag2]::SetCursorPos($x, $y)
    $input1.mi.dwFlags = 1; [void][SIDrag2]::SendInput(1, [SIDrag2+INPUT[]]@($input1), $input1mi_size)
    Start-Sleep -Milliseconds 8
  }
  Start-Sleep -Milliseconds 80
  $input1.mi.dwFlags = $up; [void][SIDrag2]::SendInput(1, [SIDrag2+INPUT[]]@($input1), $input1mi_size)
}

function Scrape50mm {
  # Broad horizontal drags covering skin band across all 5 regions
  $emu = ActivateEmu
  Write-Output "Activated EMU=$emu, scraping..."
  foreach ($y in @(345, 365, 385, 405, 425)) {
    DoDrag 290 $y 640 $y 70 2 4
    Start-Sleep -Milliseconds 120
  }
}

switch ($Action) {
  "state1" {
    Scrape50mm
    Start-Sleep -Milliseconds 1500
    Write-Output "=== After 50mm full scrape ==="
    & pico-cli interact query --package com.example.lensinspect --format json 2>&1 | Select-String "已读|复查|已检"
  }
  "threshold" {
    # Lock + boundary test - click detail card then drag near/away from barrel
    ActivateEmu
    DoDrag 450 370 450 370 1 2 4   # click on barrel to activate
    Start-Sleep -Milliseconds 1200
    Write-Output "After click on barrel - checking locked state"
    & pico-cli interact query --package com.example.lensinspect --format json 2>&1 | Select-String "已读"
  }
  "press" {
    # Extreme drag stress test
    Scrape50mm
    Start-Sleep -Milliseconds 500
    # Right drag to rotate view ~120 degrees
    ActivateEmu
    DoDrag 360 200 600 200 60 8 16
    Start-Sleep -Milliseconds 400
    DoDrag 400 300 400 480 40 8 16
    Start-Sleep -Milliseconds 800
    Write-Output "After 120 deg rotate - scrape again"
    DoDrag 290 390 640 390 70 2 4
    Start-Sleep -Milliseconds 1200
    & pico-cli interact query --package com.example.lensinspect --format json 2>&1 | Select-String "已读|复查"
  }
}
