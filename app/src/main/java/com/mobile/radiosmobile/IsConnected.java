package com.mobile.radiosmobile;

import android.bluetooth.BluetoothDevice;
import android.util.Log;

import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;

import kotlin.jvm.internal.Intrinsics;

public class IsConnected {
        public static boolean isConnected(@NotNull BluetoothDevice device) {
            Intrinsics.checkNotNullParameter(device, "device");

            try {
                Method var10000 = device.getClass().getMethod("isConnected");
                Intrinsics.checkNotNullExpressionValue(var10000, "device.javaClass.getMethod(\"isConnected\")");
                Method m = var10000;
                Object var5 = m.invoke(device);
                if (var5 == null) {
                    throw new NullPointerException("null cannot be cast to non-null type kotlin.Boolean");
                } else {
                    boolean var6 = (Boolean)var5;
                    Log.i("connected",var6+"");
                    return var6;
                }
            } catch (Exception var4) {
                throw new IllegalStateException(var4);
            }
        }

}
