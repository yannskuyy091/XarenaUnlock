package com.ashu.xarenaunlock

import android.content.Context
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.concurrent.ConcurrentHashMap

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "XArenaUnlock"
        private const val PKG_GAMESPACE = "com.transsion.gamespace.app"
        private const val PKG_SMARTPANEL = "com.transsion.smartpanel"

        private val LOGGED_KEYS = ConcurrentHashMap.newKeySet<String>()

        private val TARGET_BOOL_PROPS = mapOf(
            "ro.tr_game.shoulder_key.support" to true,
            "ro.tr_smartbutton.shoulderbutton20.feature.support" to true,
            "ro.tr_game.magic_button.support" to true,
            "ro.tr_game.four_d_vibration.support" to true,
            "ro.tr_vibrate.device.support" to true,
            "ro.tr_vibrate.realvib05.feature.support" to true,
            "ro.tr_vibrate.vibrate10.feature.support" to true,
            "ro.tr_vibrate.vibrate30.feature.support" to true,
            "ro.tran_vibrate_ontouch.support" to true,
            "ro.vendor.tran_vib_gamespace" to true,
            "ro.vendor.tran_vib3_support" to true,
            "ro.vendor.tran_vib3_z_support" to true,
            "ro.tr_game.e_sport_mode.support" to true,
            "ro.tr_game.esportsvirtualctrl.support" to true,
            "ro.tr_game.tp_esports10.feature.support" to true,
            "ro.tr_game.tp_esports20.feature.support" to true,
            "ro.tr_game.tp_esports30.feature.support" to true,
            "ro.tr_audio.esport_ap.feature.support" to true,
            "ro.tr_audio.esport_npu.feature.support" to true,
            "ro.tr_esports.thermal_config.feature.support" to true,
            "ro.tr_game.report_rate.support" to true,
            "ro.tr_mistouch.feature.support" to true,
            "ro.vendor.tran_mistouch_support" to true,
            "ro.tr_game.magic_voice.support" to true,
            "ro.tr_game.magic_voice_v2.support" to true,
            "ro.tr_game.changer.support" to true,
            "ro.tr_game.voice_touch.support" to true,
            "ro.tr_game.game_combo.support" to true,
            "ro.tr_game.ai_strategy.support" to true,
            "ro.tr_game.ella.support" to true,
            "ro.tr_game.bypass_charging.support" to true,
            "ro.tr_battery.full_scene_bypass_charging.feature.support" to true,
            "ro.tr_charge.bypass_def_on.support" to true,
            "persist.tr_thermal.pump.support" to true,
            "ro.tr_game.magnetic_fan.support" to true,
            "ro.tr_game.ray_tracing.support" to true,
            "ro.tr_display.sdr2hdr.support" to true,
            "ro.tr_perf.game.pq.support" to true,
            "ro.tr_perf.game.pq.v2.support" to true,
            "ro.tr_power.aipowerlab.support" to true,
            "ro.tr_game.enhancement.support" to true,
            "ro.tr_game.eye_care.support" to true,
            "ro.tr_game.hide_icon.support" to true,
            "ro.tr_game.user_center.support" to true,
            "ro.tr_game.guard.support" to true,
            "ro.tr_game.light_not.support" to true,
            "ro.tr_game.noti_list.support" to true,
            "ro.tr_dynamicbar.support" to true,
            "ro.tr_social.record.support" to true,
            "ro.tr_social.turbo_mode.support" to true,
            "ro.tr_video.mode.support" to true,
            "ro.tr_video.vee.support" to true,
            "ro.vendor.tran.ir.led.back" to true,
            "ro.vendor.tran_0012ir" to true
        )

        private val TARGET_CUSTOM_STRINGS = mapOf(
            "ro.tr_game.touch_master.model" to "1",
            "ro.vendor.tran.shoulder_key.sense.default" to "1"
        )
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        when (lpparam.packageName) {
            PKG_GAMESPACE -> {
                val cl = lpparam.classLoader
                hookGameSpaceApp(cl)
                hookSystemPropertiesSafe(cl)
            }
            PKG_SMARTPANEL -> {
                val cl = lpparam.classLoader
                hookSmartPanelApp(cl)
                hookSystemPropertiesSafe(cl)
            }
        }
    }

    private fun hookGameSpaceApp(cl: ClassLoader) {
        runCatching {
            val clazz = XposedHelpers.findClass("com.transsion.gamespace.manager.ShoulderKeyHelper", cl)
            XposedHelpers.findAndHookMethod(clazz, "h", Context::class.java, XC_MethodReplacement.returnConstant(true))
        }

        runCatching {
            val vmClass = XposedHelpers.findClass("com.transsion.gamespace.viewmodel.GameSpaceViewModel", cl)
            runCatching {
                XposedHelpers.findAndHookMethod(vmClass, "p", Context::class.java, XC_MethodReplacement.returnConstant(true))
            }
            runCatching {
                XposedHelpers.findAndHookMethod(vmClass, "w", XC_MethodReplacement.returnConstant(true))
            }
            runCatching {
                XposedHelpers.findAndHookMethod(
                    vmClass, "g0",
                    Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            param.args[0] = true
                        }
                    }
                )
            }
        }

        runCatching {
            val repoClass = XposedHelpers.findClass("com.transsion.magicvoice.data.MagicVoiceRepository", cl)
            XposedHelpers.findAndHookMethod(
                repoClass, "A", java.util.List::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = emptyList<Any>()
                    }
                }
            )
        }
    }

    private fun hookSmartPanelApp(cl: ClassLoader) {
        runCatching {
            val spRepo = XposedHelpers.findClass("com.transsion.gamemode.data.repository.MagicVoiceRepository", cl)
            for (method in spRepo.declaredMethods) {
                if (method.name == "getMagicVoiceBlackList") {
                    XposedBridge.hookMethod(method, XC_MethodReplacement.returnConstant(emptyList<Any>()))
                }
            }
        }

        runCatching {
            val skFunc = XposedHelpers.findClass("com.transsion.gamemode.shoulderkey.ShoulderKeyFunc", cl)
            for (method in skFunc.declaredMethods) {
                XposedBridge.hookMethod(method, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (param.hasThrowable()) {
                            param.throwable = null
                            param.result = defaultReturn(method.returnType)
                        }
                    }
                })
            }
        }

        val inspectTargets = mapOf(
            "com.transsion.gamemode.widget.logic.GameWidgetManager" to setOf("b", "d", "e", "g", "h", "i"),
            "com.transsion.gamemode.shoulderkey.ShoulderFunHelper" to setOf("n", "o", "p"),
            "com.transsion.common.command.bypass.BypassChargingManager" to setOf("b")
        )

        for ((className, methodNames) in inspectTargets) {
            val clazz = XposedHelpers.findClassIfExists(className, cl) ?: continue
            for (method in clazz.declaredMethods) {
                if (method.name in methodNames && method.returnType == Boolean::class.javaPrimitiveType) {
                    XposedBridge.hookMethod(method, object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            val argsStr = param.args?.joinToString(",") ?: ""
                            val tagKey = "${clazz.simpleName}#${method.name}($argsStr)"
                            if (LOGGED_KEYS.add(tagKey)) {
                                XposedBridge.log("$TAG: [SP-Eval] $tagKey -> ${param.result}")
                            }
                        }
                    })
                }
            }
        }
    }

    private fun hookSystemPropertiesSafe(cl: ClassLoader) {
        val propClasses = listOf(
            "android.os.SystemProperties",
            "com.transsion.hubsdk.api.os.TranSystemProperties",
            "com.transsion.hubsdk.core.os.TranThubSystemProperties",
            "com.transsion.hubsdk.aosp.os.TranAospSystemProperties"
        )

        for (className in propClasses) {
            runCatching {
                val clazz = XposedHelpers.findClass(className, cl)
                for (method in clazz.declaredMethods) {
                    if (method.parameterTypes.isEmpty() || method.parameterTypes[0] != String::class.java) continue

                    when (method.name) {
                        "get", "getString" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_CUSTOM_STRINGS[key]?.let {
                                    param.result = it
                                    return
                                }
                                val enabled = TARGET_BOOL_PROPS[key] ?: return
                                val orig = param.result as? String
                                param.result = when {
                                    orig.equals("true", true) || orig.equals("false", true) ->
                                        if (enabled) "true" else "false"
                                    else -> if (enabled) "1" else "0"
                                }
                            }
                        })
                        "getBoolean" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getInt" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = if (it) 1 else 0 }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun defaultReturn(type: Class<*>): Any? = when (type) {
        Boolean::class.javaPrimitiveType -> false
        Int::class.javaPrimitiveType -> 0
        Long::class.javaPrimitiveType -> 0L
        Float::class.javaPrimitiveType -> 0f
        Double::class.javaPrimitiveType -> 0.0
        else -> null
    }
}ig = param.result as? String
                                param.result = when {
                                    orig.equals("true", true) || orig.equals("false", true) ->
                                        if (enabled) "true" else "false"
                                    else -> if (enabled) "1" else "0"
                                }
                            }
                        })
                        "getBoolean" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getInt" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = if (it) 1 else 0 }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun defaultReturn(type: Class<*>): Any? = when (type) {
        Boolean::class.javaPrimitiveType -> false
        Int::class.javaPrimitiveType -> 0
        Long::class.javaPrimitiveType -> 0L
        Float::class.javaPrimitiveType -> 0f
        Double::class.javaPrimitiveType -> 0.0
        else -> null
    }
}
ig = param.result as? String
                                param.result = when {
                                    orig.equals("true", true) || orig.equals("false", true) ->
                                        if (enabled) "true" else "false"
                                    else -> if (enabled) "1" else "0"
                                }
                            }
                        })
                        "getBoolean" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getInt" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = if (it) 1 else 0 }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun defaultReturn(type: Class<*>): Any? = when (type) {
        Boolean::class.javaPrimitiveType -> false
        Int::class.javaPrimitiveType -> 0
        Long::class.javaPrimitiveType -> 0L
        Float::class.javaPrimitiveType -> 0f
        Double::class.javaPrimitiveType -> 0.0
        else -> null
    }
}
val clazz = XposedHelpers.findClass(className, cl)
                for (method in clazz.declaredMethods) {
                    if (method.parameterTypes.isEmpty() || method.parameterTypes[0] != String::class.java) continue

                    when (method.name) {
                        "get", "getString" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_CUSTOM_STRINGS[key]?.let {
                                    param.result = it
                                    return
                                }
                                val enabled = TARGET_BOOL_PROPS[key] ?: return
                                val orig = param.result as? String
                                val newVal = when {
                                    orig.equals("true", true) || orig.equals("false", true) ->
                                        if (enabled) "true" else "false"
                                    else -> if (enabled) "1" else "0"
                                }
                                if (LOGGED_KEYS.add("$procTag#$key")) {
                                    XposedBridge.log("$TAG: [$procTag-Prop] $key ($orig -> $newVal)")
                                }
                                param.result = newVal
                            }
                        })
                        "getBoolean" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getInt" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = if (it) 1 else 0 }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun defaultReturn(type: Class<*>): Any? = when (type) {
        Boolean::class.javaPrimitiveType -> false
        Int::class.javaPrimitiveType -> 0
        Long::class.javaPrimitiveType -> 0L
        Float::class.javaPrimitiveType -> 0f
        Double::class.javaPrimitiveType -> 0.0
        else -> null
    }
}
