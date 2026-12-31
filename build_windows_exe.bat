@echo off
pip install pyinstaller
pyinstaller --onefile --windowed --name "ShivsStudioMix_PC_v5.5" ShivsStudioMix_Desktop.py
echo Built dist\ShivsStudioMix_PC_v5.5.exe!
pause
