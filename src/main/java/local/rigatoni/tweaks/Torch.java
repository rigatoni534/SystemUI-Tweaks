package local.rigatoni.tweaks;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Handler;
import android.os.Looper;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Android's double press of the power button opens the camera. This makes it the flashlight. */
final class Torch {
    // StatusBarManager.CAMERA_LAUNCH_SOURCE_POWER_DOUBLE_TAP
    private static final int POWER_DOUBLE_TAP = 1;
    private static String id;
    private static volatile boolean on;

    static void hook(final Context context, ClassLoader loader) {
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                watch(context.getSystemService(CameraManager.class));
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        });
        XposedBridge.hookAllMethods(
                XposedHelpers.findClass("com.android.systemui.statusbar.phone.StatusBarCommandQueueCallbacks", loader),
                "onCameraLaunchGestureDetected", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!Integer.valueOf(POWER_DOUBLE_TAP).equals(param.args[0]) || id == null) return;
                        try {
                            context.getSystemService(CameraManager.class).setTorchMode(id, !on);
                            param.setResult(null);
                        } catch (Throwable t) {
                            // The torch is unavailable while an app has the camera open.
                            XposedBridge.log(t);
                        }
                    }
                });
    }

    private static void watch(CameraManager cameras) throws Exception {
        for (String camera : cameras.getCameraIdList()) {
            CameraCharacteristics info = cameras.getCameraCharacteristics(camera);
            Integer facing = info.get(CameraCharacteristics.LENS_FACING);
            if (Boolean.TRUE.equals(info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))
                    && facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                id = camera;
                break;
            }
        }
        // The tile and other apps can switch the torch too, so follow the real state.
        cameras.registerTorchCallback(new CameraManager.TorchCallback() {
            @Override
            public void onTorchModeChanged(String camera, boolean enabled) {
                if (camera.equals(id)) on = enabled;
            }
        }, new Handler(Looper.getMainLooper()));
    }
}
