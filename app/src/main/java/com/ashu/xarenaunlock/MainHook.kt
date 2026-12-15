package com.ashu.xarenaunlock

import android.content.ContentResolver
import android.provider.Settings
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam

class MainHook : IXposedHookLoadPackage {

    private val targetPackages = setOf(
        "com.transsion.gamespace.app",
        "com.transsion.smartpanel"
    )

    // Blacklist fitur khusus hardware/chip pihak ketiga yang dapat memicu crash/blank screen jika dipaksa
    private val hardwareBlockedProps = setOf(
        "ro.odm.tr_display.pixelworks.feature.support",
        "ro.tr_display.mfrc.feature.support",
        "ro.tr_project.foldable_screen.support",
        "ro.tr_project.flip_screen.support",
        "ro.os_foldable_screen_support",
        "ro.os_flip_screen_support",
        "ro.tr_game.def_off.support",
        "ro.tr_video.default_off.support",
        "ro.tr_social.default_off.support"
    )

    // Prefiks properti fitur gaming, audio, baterai, layar, dan performa Transsion
    private val allowedFeaturePrefixes = listOf(
        "ro.tr_game.",
        "ro.tr_battery.",
        "ro.tr_charge.",
        "ro.tr_audio.esport",
        "ro.tr_perf.game.",
        "ro.tr_esports.",
        "ro.tr_wifi_game_engine.",
        "ro.tr_telephony.comm.game.",
        "ro.tr_smartbutton.shoulderbutton",
        "ro.tr_vibrate.",
        "ro.tr_light.lock_brightness.",
        "ro.os_game_",
        "ro.odm_tr_powerhal.",
        "ro.tran.display.game."
    )

    private val enabledIntSettings = setOf(
        "game_mode_support",
        "support_turbo_switch",
        "game_bypass_charging",
        "bypass_charging",
        "tran_battery_full_scene_bypass_charging_switch"
    )

    override fun handleLoadPackage(lpparam: LoadPackageParam) {
        if (lpparam.packageName !in targetPackages) return

        hookSystemProperties(lpparam.classLoader)
        hookSettingsProvider(lpparam.classLoader)

        if (lpparam.packageName == "com.transsion.gamespace.app") {
            hookGameSpaceViewModel(lpparam.classLoader)
            hookGameSpaceBinder(lpparam.classLoader)
        }
    }

    private fun isTargetFeatureProp(key: String): Boolean {
        if (key in hardwareBlockedProps) return false
        if (!key.endsWith(".support")) return false
        return allowedFeaturePrefixes.any { key.startsWith(it) }
    }

    private fun hookSystemProperties(classLoader: ClassLoader) {
        val sysProps = XposedHelpers.findClassIfExists("android.os.SystemProperties", classLoader) ?: return

        runCatching {
            XposedHelpers.findAndHookMethod(
                sysProps,
                "getBoolean",
                String::class.java,
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        if (key == "persist.sys.tran.lucid.disabled") {
                            param.result = false
                        } else if (isTargetFeatureProp(key)) {
                            param.result = true
                        }
                    }
                }
            )
        }

        runCatching {
            XposedHelpers.findAndHookMethod(
                sysProps,
                "getInt",
                String::class.java,
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        if (isTargetFeatureProp(key)) {
                            param.result = 1
                        }
                    }
                }
            )
        }

        runCatching {
            XposedHelpers.findAndHookMethod(
                sysProps,
                "get",
                String::class.java,
                String::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        if (isTargetFeatureProp(key)) {
                            param.result = "1"
                        }
                    }
                }
            )
        }
    }

    private fun hookSettingsProvider(classLoader: ClassLoader) {
        val settingClasses = listOf(
            Settings.System::class.java,
            Settings.Global::class.java,
            Settings.Secure::class.java
        )

        settingClasses.forEach { clazz ->
            runCatching {
                XposedHelpers.findAndHookMethod(
                    clazz,
                    "getInt",
                    ContentResolver::class.java,
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            val name = param.args[1] as? String ?: return
                            if (name in enabledIntSettings) {
                                param.result = 1
                            }
                        }
                    }
                )
            }
        }
    }

    private fun hookGameSpaceViewModel(classLoader: ClassLoader) {
        val vmClass = XposedHelpers.findClassIfExists(
            "com.transsion.gamespace.viewmodel.GameSpaceViewModel",
            classLoader
        ) ?: return

        // Buka Magic Voice & MagicVoiceZeroScreen
        runCatching {
            XposedHelpers.findAndHookMethod(
                vmClass,
                "g0",
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = true
                        param.args[1] = true
                    }
                }
            )
        }

        // Bypass limitasi UI Trial / FreeProduct Game Accelerator
        listOf("R", "Q", "T").forEach { method ->
            runCatching {
                XposedHelpers.findAndHookMethod(vmClass, method, XC_MethodReplacement.returnConstant(true))
            }
        }

        // Sisipkan badge FPS pada semua kartu game
        runCatching {
            XposedHelpers.findAndHookMethod(
                vmClass,
                "L",
                String::class.java,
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
    }

    private fun hookGameSpaceBinder(classLoader: ClassLoader) {
        val binderClass = XposedHelpers.findClassIfExists(
            "com.transsion.gamespace.service.GameSpaceApiBinderService",
            classLoader
        ) ?: return

        // Kosongkan blacklist paket Magic Voice
        runCatching {
            XposedHelpers.findAndHookMethod(
                binderClass,
                "w",
                XC_MethodReplacement.returnConstant(ArrayList<String>())
            )
        }
    }
}
