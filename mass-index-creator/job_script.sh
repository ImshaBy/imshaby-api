#!/bin/sh
exec java -XX:MaxRAMPercentage=60 -XX:MinRAMPercentage=60 -jar /opt/app/app.jar
