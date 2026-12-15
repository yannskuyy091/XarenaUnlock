package com.ashu.xarenaunlock

import android.app.Application
import android.content.Context
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "XArenaUnlock"
        private const val TARGET_PKG = "com.transsion.gamespace.app"

        // Properti yang mengecek string "true" atau boolean true
        private val BOOLEAN_TRUE_PROPS = setOf(
            "ro.tr_smartbutton.shoulderbutton20.feature.support",
            "ro.tr_game.magic_voice.support",
            "ro.tr_game.magic_voice_v2.support",
            "ro.tr_game.ray_tracing.support",
            "ro.tr_game.report_rate.support",
            "ro.tr_game.control_engine_switch.support",
            "ro.tr_game.game_shift_heavy_mode.support",
            "ro.tr_game.network_acceleration.support",
            "ro.tr_game.xunyou_accelerate.support",
            "ro.tr_game.eye_care.support",
            "ro.tr_game.hot_space.support",
            "ro.tr_game.hide_icon.support",
            "ro.tr_game.user_center.support",
            "ro.tr_game.shoulder_key.support",
            "ro.tr_game.tp_esports10.feature.support",
            "ro.tr_game.tp_esports20.feature.support",
            "ro.tr_game.tp_esports30.feature.support",
            "ro.tr_telephony.comm.game.engine.v2.support",
            "ro.tr_vibrate.realvib05.feature.support",
            "ro.tr_vibrate.vibrate10.feature.support",
            "ro.tr_vibrate.vibrate20.feature.support",
            "ro.tr_vibrate.vibrate30.feature.support",
            "ro.tr_vibrate.vibrate30_z.feature.support",
            "ro.tr_stk.athena.feature.support",
            "ro.tr_aiassistant.feature.support"
        )

        // Properti bertipe angka (1)
        private val INT_ONE_PROPS = setOf(
            "ro.tr_perf.game.pq.v2.support",
            "ro.tr_perf.perf_feature.level",
            "ro.tr_game.control_adjustment.model",
            "ro.tr_game.touch_master.model"
        )
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG) return

        XposedBridge.log("$TAG: Loaded in pkg=${lpparam.packageName}, process=${lpparam.processName}")

        hookSystemProperties(lpparam.classLoader)
        applyAppHooks(lpparam.classLoader)

        safeHook("Application.attach") {
            XposedHelpers.findAndHookMethod(
                Application::class.java,
                "attach",
                Context::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val ctx = param.args[0] as? Context ?: return
                        applyAppHooks(ctx.classLoader)
                    }
                }
            )
        }
    }

    private fun hookSystemProperties(cl: ClassLoader) {
        safeHook("SystemProperties") {
            val spClass = XposedHelpers.findClass("android.os.SystemProperties", cl)

            XposedHelpers.findAndHookMethod(
                spClass,
                "get",
                String::class.java,
                String::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        val defVal = param.args[1] as? String ?: ""
                        if (key in BOOLEAN_TRUE_PROPS) {
                            param.result = if (defVal == "false" || defVal == "true") "true" else "1"
                            XposedBridge.log("$TAG: [SP.get] $key -> ${param.result}")
                        } else if (key in INT_ONE_PROPS) {
                            param.result = "1"
                            XposedBridge.log("$TAG: [SP.get] $key -> 1")
                        }
                    }
                }
            )

            XposedHelpers.findAndHookMethod(
                spClass,
                "get",
                String::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        if (key in BOOLEAN_TRUE_PROPS) {
                            param.result = if (key.contains("shoulderbutton20")) "true" else "1"
                            XposedBridge.log("$TAG: [SP.get1] $key -> ${param.result}")
                        } else if (key in INT_ONE_PROPS) {
                            param.result = "1"
                            XposedBridge.log("$TAG: [SP.get1] $key -> 1")
                        }
                    }
                }
            )

            XposedHelpers.findAndHookMethod(
                spClass,
                "getBoolean",
                String::class.java,
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        if (key in BOOLEAN_TRUE_PROPS || key in INT_ONE_PROPS) {
                            param.result = true
                            XposedBridge.log("$TAG: [SP.getBoolean] $key -> true")
                        }
                    }
                }
            )

            XposedHelpers.findAndHookMethod(
                spClass,
                "getInt",
                String::class.java,
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        if (key in BOOLEAN_TRUE_PROPS || key in INT_ONE_PROPS) {
                            param.result = 1
                            XposedBridge.log("$TAG: [SP.getInt] $key -> 1")
                        }
                    }
                }
            )
        }
    }

    private fun applyAppHooks(cl: ClassLoader) {
        // 1. ShoulderKeyHelper.h(Context) -> true
        safeHook("ShoulderKeyHelper.h") {
            val clazz = XposedHelpers.findClassIfExists(
                "com.transsion.gamespace.manager.ShoulderKeyHelper",
                cl
            ) ?: return@safeHook

            XposedHelpers.findAndHookMethod(
                clazz,
                "h",
                Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )
            XposedBridge.log("$TAG: [OK] ShoulderKeyHelper.h(Context) -> true")
        }

        // 2. GameSpaceViewModel (w, g0, dan isGameGuardSupport)
        safeHook("GameSpaceViewModel") {
            val vmClass = XposedHelpers.findClassIfExists(
                "com.transsion.gamespace.viewmodel.GameSpaceViewModel",
                cl
            ) ?: return@safeHook

            XposedHelpers.findAndHookMethod(
                vmClass,
                "w",
                Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )

            XposedHelpers.findAndHookMethod(
                vmClass,
                "g0",
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = true
                    }
                }
            )

            for (m in vmClass.declaredMethods) {
                if (m.name == "isGameGuardSupport" && m.returnType == Boolean::class.javaPrimitiveType) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(true))
                    XposedBridge.log("$TAG: [OK] GameSpaceViewModel.isGameGuardSupport -> true")
                }
            }
            XposedBridge.log("$TAG: [OK] GameSpaceViewModel hooked")
        }

        // 3. MagicVoiceRepository.A(List) -> mutable empty ArrayList
        safeHook("MagicVoiceRepository.A") {
            val repoClass = XposedHelpers.findClassIfExists(
                "com.transsion.magicvoice.data.MagicVoiceRepository",
                cl
            ) ?: return@safeHook

            XposedHelpers.findAndHookMethod(
                repoClass,
                "A",
                java.util.List::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = java.util.ArrayList<Any>()
                    }
                }
            )
            XposedBridge.log("$TAG: [OK] MagicVoiceRepository.A(List) -> mutable ArrayList")
        }
    }

    private inline fun safeHook(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            XposedBridge.log("$TAG: [ERR] $name -> ${t.javaClass.simpleName}: ${t.message}")
        }
    }
}
