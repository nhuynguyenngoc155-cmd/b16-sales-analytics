@echo off
setlocal
cd /d "%~dp0"

rem === Thu muc TEMP chua file .class (nam ngoai project, khong bi dua vao Git) ===
set "WORK=%TEMP%\b16-sales-analytics"
set "OUT=%WORK%\classes"
set "LIST=%WORK%\sources.txt"

where javac >nul 2>&1
if errorlevel 1 (
    echo [LOI] Khong tim thay javac. Hay cai JDK 17 tro len va them vao PATH.
    goto :end
)

rem === Don sach thu muc cu roi tao lai ===
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"

rem === Lap danh sach tat ca file .java trong src\main\java ===
> "%LIST%" (
    for /r "src\main\java" %%f in (*.java) do (
        set "p=%%f"
        setlocal enabledelayedexpansion
        echo "!p:\=/!"
        endlocal
    )
)

echo Dang bien dich vao: %OUT%
javac -encoding UTF-8 -d "%OUT%" "@%LIST%"
if errorlevel 1 (
    echo [LOI] Bien dich that bai.
    goto :end
)
echo Bien dich xong. Dang chay...
echo ----------------------------------------

java -cp "%OUT%" b16.Main %*

:end
echo.
pause
endlocal
