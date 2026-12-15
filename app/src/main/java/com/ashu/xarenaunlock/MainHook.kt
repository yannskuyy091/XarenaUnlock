package com.ashu.xarenaunlock

import android.content.ContentResolver
import android.content.res.Resources
import android.provider.Settings
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam

class MainHook : IXposedHookLoadPackage {

    private val targetPackages = setOf(
        "com.transsion.gamespace.app",
        "com.transsion.smartpanel"
    )

    private val blockedProps = setOf(
        "ro.odm.tr_display.pixelworks.feature.support",
        "ro.tr_display.mfrc.feature.support",
        "ro.tr_project.foldable_screen.support",
        "ro.tr_project.flip_screen.support",
        "ro.os_foldable_screen_support",
        "ro.os_flip_screen_support",
        "ro.tr_game.def_off.support",
        "ro.tr_video.default_off.support",
        "ro.tr_social.default_off.support",
        "ro.os_1g_go.support",
        "ro.os_2g_go.support",
        "ro.os_3g_go.support",
        "ro.os_go.support"
    )

    private val modelProps = mapOf(
        "ro.tr_game.touch_master.model" to "1",
        "ro.tr_game.control_adjustment.model" to "1",
        "ro.tr_audio.noisereduce.model" to "1",
        "persist.sys.tran.device.name" to "Infinix GT 30 Pro"
    )

    private val enabledIntSettings = setOf(
        "game_mode_support",
        "support_turbo_switch",
        "game_bypass_charging",
        "bypass_charging",
        "tran_battery_full_scene_bypass_charging_switch"
    )

    private val enabledStringSettings = setOf(
        "game_mode_support",
        "support_turbo_switch",
        "game_bypass_charging",
        "bypass_charging",
        "tran_battery_full_scene_bypass_charging_switch"
    )

    override fun handleLoadPackage(lpparam: LoadPackageParam) {
        if (lpparam.packageName !in targetPackages) return

        hookSystemProperties(lpparam.classLoader)
        hookSettingsProvider()
        hookOverlayResources()

        if (lpparam.packageName == "com.transsion.gamespace.app") {
            hookGameSpaceViewModel(lpparam.classLoader)
            hookGameSpaceBinder(lpparam.classLoader)
        }
    }

    private fun isSupportedFeatureKey(key: String): Boolean {
        if (key in blockedProps) return false
        return key.endsWith(".support") && (
            key.startsWith("ro.tr_") ||
            key.startsWith("ro.os_") ||
            key.startsWith("ro.odm") ||
            key.startsWith("ro.tran") ||
            key.startsWith("ro.vendor.tran")
        )
    }

    private fun hookSystemProperties(classLoader: ClassLoader) {
        val sysProps = XposedHelpers.findClassIfExists("android.os.SystemProperties", classLoader) ?: return

        safeHook(sysProps, "getBoolean", String::class.java, Boolean::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val key = param.args[0] as? String ?: return
                    if (key == "persist.sys.tran.lucid.disabled") {
                        param.result = false
                    } else if (isSupportedFeatureKey(key)) {
                        param.result = true
                    }
                }
            }
        )

        safeHook(sysProps, "getInt", String::class.java, Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val key = param.args[0] as? String ?: return
                    if (isSupportedFeatureKey(key)) {
                        param.result = 1
                    }
                }
            }
        )

        val stringHook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val key = param.args[0] as? String ?: return
                modelProps[key]?.let {
                    param.result = it
                    return
                }
                if (isSupportedFeatureKey(key)) {
                    param.result = "1"
                }
            }
        }

        safeHook(sysProps, "get", String::class.java, String::class.java, stringHook)
        safeHook(sysProps, "get", String::class.java, stringHook)
    }

    private fun hookOverlayResources() {
        safeHook(Resources::class.java, "getBoolean", Int::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val res = param.thisObject as Resources
                    val id = param.args[0] as Int
                    val name = runCatching { res.getResourceEntryName(id) }.getOrNull() ?: return
                    if ((name.startsWith("config_support") || name.startsWith("is_support") ||
                            name.contains("magic_voice") || name.contains("bypass_charging")) &&
                        !name.contains("fold") && !name.contains("flip") && !name.contains("pixelworks")
                    ) {
                        param.result = true
                    }
                }
            }
        )
    }

    private fun hookSettingsProvider() {
        listOf(Settings.System::class.java, Settings.Global::class.java, Settings.Secure::class.java).forEach { clazz ->
            safeHook(clazz, "getInt", ContentResolver::class.java, String::class.java, Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val name = param.args[1] as? String ?: return
                        if (name in enabledIntSettings) {
                            param.result = 1
                        }
                    }
                }
            )

            safeHook(clazz, "getString", ContentResolver::class.java, String::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val name = param.args[1] as? String ?: return
                        if (name in enabledStringSettings) {
                            param.result = "1"
                        }
                    }
                }
            )
        }
    }

    private fun hookGameSpaceViewModel(classLoader: ClassLoader) {
        val vmClass = XposedHelpers.findClassIfExists(
            "com.transsion.gamespace.viewmodel.GameSpaceViewModel",
            classLoader
        ) ?: return

        safeHook(vmClass, "g0", Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    param.args[0] = true
                    param.args[1] = true
                }
            }
        )

        listOf("R", "Q", "T").forEach { methodName ->
            safeHook(vmClass, methodName, XC_MethodReplacement.returnConstant(true))
        }

        safeHook(vmClass, "L", String::class.java,
            object : XC_MethodHook() {
                @Suppress("UNCHECKED_CAST")
                override fun afterHookedMethod(param: MethodHookParam) {
                    val tags = (param.result as? ArrayList<String>) ?: ArrayList()
                    if (!tags.contains("FPS")) tags.add(0, "FPS")
                    param.result = tags
                }
            }
        )
    }

    private fun hookGameSpaceBinder(classLoader: ClassLoader) {
        val binderClass = XposedHelpers.findClassIfExists(
            "com.transsion.ipctunnel.service.impl.GameSpaceApiService\$GameSpaceApiBinderService",
            classLoader
        ) ?: return

        binderClass.declaredMethods
            .filter { it.parameterCount == 0 && List::class.java.isAssignableFrom(it.returnType) }
            .forEach { method ->
                runCatching {
                    XposedBridge.hookMethod(method, XC_MethodReplacement.returnConstant(ArrayList<String>()))
                    XposedBridge.log("XArenaUnlock: Hooked binder list method ${method.name}")
                }
            }
    }

    private fun safeHook(clazz: Class<*>, methodName: String, vararg args: Any?) {
        runCatching {
            val found = XposedHelpers.findMethodExactIfExists(clazz, methodName, *args)
            if (found != null) {
                XposedHelpers.findAndHookMethod(clazz, methodName, *args)
            } else {
                XposedBridge.log("XArenaUnlock: Skip missing method ${clazz.name}#$methodName")
            }
        }.onFailure {
            XposedBridge.log("XArenaUnlock: Failed hook ${clazz.name}#$methodName -> ${it.message}")
        }
    }
}
