@echo off
SET ANT_PATH="C:\Program Files\Apache NetBeans\extide\ant\bin\ant.bat"
SET PROJECT_PATH=C:\Users\zahra\Downloads\v4\AirLineSystemTraning

echo Starting SkyWings Airline System...
echo.

call %ANT_PATH% -f "%PROJECT_PATH%" -Dnb.internal.action.name=run.single -Djavac.includes=airlinesystem/Main.java -Drun.class=airlinesystem.Main run-single

pause