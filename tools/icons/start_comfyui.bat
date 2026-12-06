@echo off
REM Start ComfyUI on loopback only, no browser, at a fixed port.
REM The portable tree keeps its own Python; this never touches the system one.
setlocal
set "COMFY=D:\G2AI\ComfyUI_windows_portable"
set "PY=%COMFY%\python_embeded\python.exe"
set "PORT=8188"

"%PY%" "%COMFY%\ComfyUI\main.py" ^
  --listen 127.0.0.1 ^
  --port %PORT% ^
  --disable-auto-launch ^
  --preview-method none ^
  --output-directory "%COMFY%\ComfyUI\output"

endlocal
