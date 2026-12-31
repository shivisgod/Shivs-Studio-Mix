@echo off
pip install pyinstaller
pyinstaller --onefile --windowed --name "ShivsStudioMix_PC_v6.0" ShivsStudioMix_Desktop.py
echo Built dist\ShivsStudioMix_PC_v6.0.exe!
pause
