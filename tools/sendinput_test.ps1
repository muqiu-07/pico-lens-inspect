Add-Type -AssemblyName System.Drawing
Add-Type @"
using System;
using System.Runtime.InteropServices;
public class SI {
  [DllImport("shcore.dll")] public static extern int SetProcessDpiAwareness(int v);
  [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] public static extern uint SendInput(uint n, INPUT[] p, int cb);
  [StructLayout(LayoutKind.Sequential)]
  public struct INPUT { public uint type; public MOUSEINPUT mi; }
  [StructLayout(LayoutKind.Sequential)]
  public struct MOUSEINPUT { public int dx; public int dy; public uint mouseData; public uint dwFlags; public uint time; public UIntPtr dwExtraInfo; }
  public const uint MOVE=0x0001, LDOWN=0x0002, LUP=0x0004, RDOWN=0x0008, RUP=0x0010, ABS=0x8000;
  public static void Mouse(uint flags, int dx, int dy) {
    INPUT[] inp = new INPUT[1];
    inp[0].type = 0;
    inp[0].mi.dx = dx; inp[0].mi.dy = dy;
    inp[0].mi.dwFlags = flags;
    inp[0].mi.dwExtraInfo = UIntPtr.Zero;
    SendInput(1, inp, Marshal.SizeOf(typeof(INPUT)));
  }
}
"@
[void][SI]::SetProcessDpiAwareness(2)

function Drag($x1,$y1,$x2,$y2,$steps,$btn) {
  $down = if($btn -eq 'L'){[SI]::LDOWN}else{[SI]::RDOWN}
  $up   = if($btn -eq 'L'){[SI]::LUP}else{[SI]::RUP}
  [void][SI]::SetCursorPos($x1,$y1); Start-Sleep -Milliseconds 200
  [SI]::Mouse($down,0,0); Start-Sleep -Milliseconds 100
  for($i=1;$i -le $steps;$i++){
    $x=[int]($x1+($x2-$x1)*$i/$steps); $y=[int]($y1+($y2-$y1)*$i/$steps)
    [void][SI]::SetCursorPos($x,$y)
    [SI]::Mouse([SI]::MOVE,0,0)
    Start-Sleep -Milliseconds 12
  }
  Start-Sleep -Milliseconds 80
  [SI]::Mouse($up,0,0)
}

# 先点击模拟器标题栏确保焦点
[void][SI]::SetCursorPos(200,20); Start-Sleep -Milliseconds 200
[SI]::Mouse([SI]::LDOWN,0,0); Start-Sleep -Milliseconds 60; [SI]::Mouse([SI]::LUP,0,0)
Start-Sleep -Milliseconds 600

# 右键拖动：把视角向右转（面板目前偏左，镜头在左下），让面板居中
Drag 400 700 1100 700 40 R
Start-Sleep -Milliseconds 700

# 截屏
$bmp=New-Object System.Drawing.Bitmap 1481,1529
$g=[System.Drawing.Graphics]::FromImage($bmp)
$g.CopyFromScreen(0,0,0,0,(New-Object System.Drawing.Size 1481,1529))
$bmp.Save("C:\Users\hopeautumn\Documents\Trae-CN\default\pico-lens-inspect\shots\si-test.png")
$g.Dispose();$bmp.Dispose()
"done"
