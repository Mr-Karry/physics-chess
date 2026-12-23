@echo off
cd /d D:\whaletest\crazychess\java-edition
java -Dpc.dump=true -cp out\classes dev.whale.physicschess.Main > out\run-out.log 2> out\run-err.log
