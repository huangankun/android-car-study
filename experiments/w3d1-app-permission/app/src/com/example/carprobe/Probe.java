package com.example.carprobe;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;

import android.car.Car;
import android.car.VehiclePropertyIds;
import android.car.hardware.CarPropertyValue;
import android.car.hardware.property.CarPropertyManager;

/**
 * W3D1 App 侧权限探针：不带任何 android.car.permission.* 声明，
 * 依次尝试「读 HVAC 温度」「写 HVAC 温度」「读只写属性」「读 vendor 组属性」，
 * 每一步的成败与异常类型打到 logcat，tag=CARPROBE。
 */
public class Probe extends Activity {
    private static final String TAG = "CARPROBE";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.i(TAG, "=START= uid=" + android.os.Process.myUid()
                + " pkg=" + getPackageName());
        new Thread(new Runnable() {
            @Override
            public void run() {
                Car car = null;
                try {
                    car = Car.createCar(Probe.this);
                    Log.i(TAG, "createCar OK, connected=" + car.isConnected());
                    CarPropertyManager pm =
                            (CarPropertyManager) car.getCarManager(Car.PROPERTY_SERVICE);
                    Log.i(TAG, "getCarManager OK, pm=" + pm);

                    // 1) 读分区可写属性（HVAC_TEMPERATURE_SET, area 0x31）
                    try {
                        CarPropertyValue v = pm.getProperty(
                                VehiclePropertyIds.HVAC_TEMPERATURE_SET, 0x31);
                        Log.i(TAG, "GET temp OK value=" + v.getValue()
                                + " status=" + v.getStatus());
                    } catch (Throwable t) {
                        Log.e(TAG, "GET temp DENIED " + t.getClass().getName()
                                + ": " + t.getMessage());
                    }

                    // 2) 写同一属性
                    try {
                        pm.setProperty(Float.class,
                                VehiclePropertyIds.HVAC_TEMPERATURE_SET, 0x31, 21.0f);
                        Log.i(TAG, "SET temp OK");
                    } catch (Throwable t) {
                        Log.e(TAG, "SET temp DENIED " + t.getClass().getName()
                                + ": " + t.getMessage());
                    }

                    // 3) 读只写属性（SEAT_MEMORY_SELECT, area 0x1）
                    try {
                        CarPropertyValue v = pm.getProperty(
                                VehiclePropertyIds.SEAT_MEMORY_SELECT, 0x1);
                        Log.i(TAG, "GET seatmem OK value=" + v.getValue());
                    } catch (Throwable t) {
                        Log.e(TAG, "GET seatmem DENIED " + t.getClass().getName()
                                + ": " + t.getMessage());
                    }

                    // 4) 读需要车速权限的属性（PERF_VEHICLE_SPEED）
                    try {
                        CarPropertyValue v = pm.getProperty(
                                VehiclePropertyIds.PERF_VEHICLE_SPEED, 0);
                        Log.i(TAG, "GET speed OK value=" + v.getValue());
                    } catch (Throwable t) {
                        Log.e(TAG, "GET speed DENIED " + t.getClass().getName()
                                + ": " + t.getMessage());
                    }
                } catch (Throwable t) {
                    Log.e(TAG, "BOOTSTRAP FAIL " + t.getClass().getName()
                            + ": " + t.getMessage());
                } finally {
                    if (car != null) {
                        car.disconnect();
                    }
                    Log.i(TAG, "=END=");
                }
            }
        }).start();
    }
}