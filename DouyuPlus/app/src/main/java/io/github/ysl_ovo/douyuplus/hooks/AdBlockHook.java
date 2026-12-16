package io.github.ysl_ovo.douyuplus.hooks;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import io.github.ysl_ovo.douyuplus.DouyuLog;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 核心广告拦截与界面纯净 Hook (稳定零崩溃版)
 * 1. 秒进主页: 官方 show_ad = false 白名单
 * 2. 弹幕区推广广告与横幅拦截
 * 3. 直播间底栏强保快捷弹幕、四个小方块互动玩法、黄色礼物盒三键常驻显示，仅剔除劣质手游与带货小店
 * 4. 彻底铲除语音厅悬浮窗与挂件广告（玩机器 6657、冬瓜强 63136 等直播间）
 * 5. 彻底铲除直播间右下角劣质手游大卡片（烈焰觉醒、仙逆H5、中插广告 AdMidRoll）
 * 6. 彻底拔除全屏右下角活动大挂件（三团联动卡片大挂件、BigPendantView、EntriesGroup）
 * 7. 官方业务总开关 LiveRoomBizSwitch 精准管控
 */
public class AdBlockHook {
    private static final String TAG = "DouyuPlus_AdBlock";
    private static int sHookedRules = 0;
    private static int sDisabledViews = 0;

    public static void hook(final XC_LoadPackage.LoadPackageParam lpparam) {
        sHookedRules = 0;
        sDisabledViews = 0;

        // 1. 冷启动开屏广告：设置官方 show_ad = false 白名单标志，直接秒进主页
        try {
            Class<?> launcherCls = XposedHelpers.findClass("tv.douyu.view.activity.launcher.DYLauncherActivity", lpparam.classLoader);
            XposedHelpers.findAndHookMethod(launcherCls, "onCreate", "android.os.Bundle", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Activity activity = (Activity) param.thisObject;
                    Intent intent = activity.getIntent();
                    if (intent != null) {
                        intent.putExtra("show_ad", false);
                        DouyuLog.d(TAG, "DYLauncherActivity: forced show_ad = false (Instant Launch)");
                    }
                }
            });
            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook DYLauncherActivity", t);
        }

        // 2. 热启动开屏广告：拦截 HotStartSplashActivity / HotStartSplashAd
        try {
            Class<?> hotSplashAct = XposedHelpers.findClass("com.douyu.module.ad.launch.HotStartSplashActivity", lpparam.classLoader);
            XposedHelpers.findAndHookMethod(hotSplashAct, "onCreate", "android.os.Bundle", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    ((Activity) param.thisObject).finish();
                    DouyuLog.d(TAG, "HotStartSplashActivity auto-finished");
                }
            });
            sHookedRules++;
        } catch (Throwable ignored) {}

        try {
            Class<?> hotStartCls = XposedHelpers.findClass("com.douyu.module.ad.launch.HotStartSplashAd", lpparam.classLoader);
            for (Method m : hotStartCls.getDeclaredMethods()) {
                if (m.getParameterTypes().length == 1 && Context.class.isAssignableFrom(m.getParameterTypes()[0])) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
        } catch (Throwable ignored) {}

        // 3. 弹幕区推广广告：拦截 DanmuAdNeuron
        try {
            Class<?> danmuAdCls = XposedHelpers.findClass("com.douyu.module.player.p.danmuad.DanmuAdNeuron", lpparam.classLoader);
            for (Method m : danmuAdCls.getDeclaredMethods()) {
                Class<?>[] pTypes = m.getParameterTypes();
                if (pTypes.length == 1 && List.class.isAssignableFrom(pTypes[0])) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                } else if (m.getName().equals("OE") && pTypes.length == 0) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
            sHookedRules++;
        } catch (Throwable ignored) {}

        // 4. 业务横幅与悬浮广告：拦截 MADProvider
        try {
            Class<?> madProviderCls = XposedHelpers.findClass("com.douyu.module.ad.MADProvider", lpparam.classLoader);
            for (Method m : madProviderCls.getDeclaredMethods()) {
                if (m.getName().equals("zj") || m.getName().equals("z7")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(null));
                }
            }
        } catch (Throwable ignored) {}

        // 5. 主播专有横幅 (LiveBannerNeuron & LiveBannerSdk & LiveBannerView)
        try {
            Class<?> liveBannerNeuronCls = XposedHelpers.findClass("com.douyu.module.player.p.livebanner.LiveBannerNeuron", lpparam.classLoader);
            for (Method m : liveBannerNeuronCls.getDeclaredMethods()) {
                if (m.getName().equals("BE")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
        } catch (Throwable ignored) {}

        try {
            Class<?> liveBannerSdkCls = XposedHelpers.findClass("com.douyu.sdk.livebanner.LiveBannerSdk", lpparam.classLoader);
            for (Method m : liveBannerSdkCls.getDeclaredMethods()) {
                if (m.getName().equals("b")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
        } catch (Throwable ignored) {}

        hookViewToGone(lpparam, "com.douyu.sdk.livebanner.widget.LiveBannerLayout");

        // 6. 彻底铲除中插劣质游戏卡片广告 (AdMidRollNeuron, AdMidRollView)
        hookAdMidRoll(lpparam);

        // 7. 彻底拔除竖屏视频下方与弹幕区之间的屏下横幅及推广广告
        hookPortraitUnderScreenBannerAds(lpparam);

        // 8. 彻底拔除星海带货与弹幕卡片广告（劣质游戏卡片推广如烈焰觉醒、底栏粉色小手提袋）
        hookAnimatedAdAndDanmuCard(lpparam);

        // 8. 彻底铲除新版斗鱼小店带货系统（底栏粉色小手提袋、商品气泡：RamboShoppingNeuron / RamboNewShoppingViewController）
        hookRamboNewShopping(lpparam);

        // 9. 彻底拔除全屏右下角活动大挂件 (BigPendantView)
        hookBigPendant(lpparam);

        // 10. 彻底拔除全屏活动大卡片（三团联动大挂件 TribeUserPendant / TribeCallingFlagView）
        hookTribePendant(lpparam);

        // 11. 拔除其他已知悬浮广告与推广 Function
        hookMiscAdFunctions(lpparam);

        // 12. 彻底铲除穿山甲/PTG 原生广告与联运劣质手游大卡片（烈焰觉醒、仙逆）
        hookPtgAdSdk(lpparam);

        // 13. 彻底拔除全屏右下角活动大卡片（三团联动大卡片、ActiveEntryPresenter）
        hookActiveEntryPendant(lpparam);

        // 14. 彻底铲除语音厅悬浮窗与挂件广告（玩机器 6657、冬瓜强 63136 等直播间）
        hookVoiceAccompany(lpparam);

        // 15. 直播间底栏功能按键保活恢复（快捷弹幕、四个小方块互动玩法、黄色礼物盒常驻显示）
        hookRestoreBottomBarButtons(lpparam);

        // 16. 彻底铲除发现页（推荐流）、动态页等信息流广告卡片
        hookFeedAds(lpparam);

        // 17. 屏蔽首页周期性弹出的青少年模式引导弹窗
        hookYoungModeGuideDialog(lpparam);

        Log.i(TAG, "Hooked AdBlock (" + sHookedRules + " rules, " + sDisabledViews + " views disabled)");
    }

    /**
     * 优雅屏蔽首页青少年模式引导弹窗 (YoungModeGuideDialog)：
     * 1. 主防线：在 YoungModeMgr.l(Activity) 返回后将 true 改写为 false，保留其内部防沉迷状态同步，
     *    并让 YoungModeGuideHelper.checkShow 自然走 next() 推进 DialogMgr 优先级队列；
     * 2. 兜底防线：拦截 YoungModeMgr.q(Activity, OnDismissListener)，若被直接调用则触发 onDismiss
     *    回调防队列阻塞并跳过弹窗创建。
     */
    private static void hookYoungModeGuideDialog(final XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> youngMgrCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.young.YoungModeMgr",
                    lpparam.classLoader
            );
            if (youngMgrCls == null) {
                return;
            }

            XposedHelpers.findAndHookMethod(
                    youngMgrCls,
                    "l",
                    Activity.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            if (Boolean.TRUE.equals(param.getResult())) {
                                param.setResult(false);
                                DouyuLog.d(TAG, "Suppressed YoungModeGuideDialog trigger (YoungModeMgr.l -> false)");
                            }
                        }
                    }
            );
            sHookedRules++;

            Class<?> onDismissCls = XposedHelpers.findClassIfExists(
                    "com.douyu.lib.prioritydialog.OnDismissListener",
                    lpparam.classLoader
            );
            if (onDismissCls != null) {
                XposedHelpers.findAndHookMethod(
                        youngMgrCls,
                        "q",
                        Activity.class,
                        onDismissCls,
                        new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                Object listener = param.args.length > 1 ? param.args[1] : null;
                                if (listener != null) {
                                    try {
                                        XposedHelpers.callMethod(listener, "onDismiss");
                                    } catch (Throwable ignored) {}
                                }
                                param.setResult(null);
                                DouyuLog.d(TAG, "Blocked direct YoungModeMgr.q call");
                            }
                        }
                );
                sHookedRules++;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook YoungModeMgr for guide dialog suppression", t);
        }
    }

    /**
     * 彻底铲除语音厅悬浮窗与右侧活动挂件广告
     * 覆盖主播：玩机器(6657)、冬瓜强(63136)等各大语音厅/陪玩直播间
     */
    private static void hookVoiceAccompany(final XC_LoadPackage.LoadPackageParam lpparam) {
        // 1. 全局业务总开关 LiveRoomBizSwitch 精准拦截 ACCOMPANY_GANG、RN_HAPPY_GANG 开关
        try {
            Class<?> bizSwitchCls = XposedHelpers.findClass(
                    "com.douyu.sdk.liveroombizswitch.LiveRoomBizSwitch",
                    lpparam.classLoader
            );
            Class<?> bizKeyCls = XposedHelpers.findClass(
                    "com.douyu.sdk.liveroombizswitch.BizSwitchKey",
                    lpparam.classLoader
            );

            XC_MethodHook switchHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.args.length > 0 && param.args[0] != null) {
                        String keyName = param.args[0].toString();
                        if (keyName.contains("ACCOMPANY") || keyName.equals("VOICE_DANMU")
                                || keyName.contains("HAPPY_GANG") || keyName.equals("RAMBO_PENDENT")) {
                            param.setResult(false); // 强制关闭语音厅、陪玩与右侧大挂件业务
                        } else if (keyName.equals("RAMBO_BOTTOM_FUNCTION") || keyName.equals("INPUT_FRAME_INTERACTIVE_ENTRANCES")) {
                            param.setResult(true);  // 强保底栏正常功能区不被隐藏
                        }
                    }
                }
            };

            XposedHelpers.findAndHookMethod(bizSwitchCls, "i", bizKeyCls, switchHook);
            XposedHelpers.findAndHookMethod(bizSwitchCls, "j", bizKeyCls, boolean.class, switchHook);
            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook LiveRoomBizSwitch for voice accompany", t);
        }

        // 2. 拦截 AudioPendantNeuron (语音厅 RN 挂件神经元)，阻断其加载
        try {
            Class<?> audioPendantCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.audiopendant.AudioPendantNeuron",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(audioPendantCls, "zE", XC_MethodReplacement.DO_NOTHING);
            for (Method m : audioPendantCls.getDeclaredMethods()) {
                if (m.getName().equals("EE")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
            sHookedRules++;
        } catch (Throwable ignored) {}

        // 3. 拦截 AudioVAFloatPresenter (语音厅悬浮球/浮窗业务逻辑调度)
        try {
            Class<?> presenterCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.audiolive.mvp.presenter.AudioVAFloatPresenter",
                    lpparam.classLoader
            );
            for (Method m : presenterCls.getDeclaredMethods()) {
                XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
            }
            sHookedRules++;
        } catch (Throwable ignored) {}

        // 4. 拦截 VAPendantManager (右侧语音厅活动大挂件)
        try {
            Class<?> vaPendantCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.voiceaccompany.VAPendantManager",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(vaPendantCls, "A", XC_MethodReplacement.returnConstant(false));
            for (Method m : vaPendantCls.getDeclaredMethods()) {
                if (m.getName().equals("S")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
            sHookedRules++;
        } catch (Throwable ignored) {}

        // 5. 拦截 VAFloatView 业务弹窗触发 yb 方法
        try {
            Class<?> vaFloatCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.voiceaccompany.view.VAFloatView",
                    lpparam.classLoader
            );
            for (Method m : vaFloatCls.getDeclaredMethods()) {
                if (m.getName().equals("yb")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
        } catch (Throwable ignored) {}

        // 6. 彻底隐藏语音厅悬浮窗与所有相关视图组件
        hookViewToGone(lpparam, "com.douyu.module.player.p.voiceaccompany.view.VAFloatView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.voiceaccompany.view.VaRankView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.voiceaccompany.view.VAFunctionContainer");
        hookViewToGone(lpparam, "com.douyu.module.player.p.voiceaccompany.view.VAGiftTiper");
        hookViewToGone(lpparam, "com.douyu.module.player.p.voiceaccompany.view.VASwitchButton");
        hookViewToGone(lpparam, "com.douyu.module.player.p.audiolive.mvp.view.AudioInteractionView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.audiolive.rank.view.AudioRankEnteranceView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.audiolive.mvp.widget.AudioBarsController");
        hookViewToGone(lpparam, "com.douyu.module.player.p.audiolive.mvp.widget.AudioIconsArrowView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.audiolive.mvp.view.AudioGalleryView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.socialinteraction.view.VSAudioRightWidgetView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.socialinteraction.view.left.pendant.VSAudioLeftPendantView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.audiopendant.papi.AudioRnSmallPendantContainer");
    }

    /**
     * 直播间底栏正规按键强保恢复
     * 解决“刚进一瞬间能看到礼物和互动按钮，马上就没了”的根本缺陷
     * 1. 快捷弹幕 (IFConvenientFunction & ConvenientRamboPortraitFunctionBiz) 稳定常驻
     * 2. 四个小方块互动玩法入口 (IFInteractiveEntrancesFunction) 稳定常驻
     * 3. 黄色礼物盒 (IFOutsideGiftFunction & OutsideGiftEntranceView) 稳定常驻
     * 4. 强保右侧功能区容器 this.j (0x7f0a363b) 永久可见，输入框不横向拉伸占满
     */
    private static void hookRestoreBottomBarButtons(final XC_LoadPackage.LoadPackageParam lpparam) {
        // 1. 强保右侧容器 InputFrameView.this.j (0x7f0a363b) 永久可见，拦截被设为 GONE
        try {
            Class<?> inputFrameViewCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.inputframe.InputFrameView",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(inputFrameViewCls, "s0", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        View j = (View) XposedHelpers.getObjectField(param.thisObject, "j");
                        if (j != null) {
                            j.setVisibility(View.VISIBLE);
                        }
                    } catch (Throwable ignored) {}
                }
            });

            XposedHelpers.findAndHookMethod(inputFrameViewCls, "H0", boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    param.args[0] = false;
                    try {
                        XposedHelpers.setBooleanField(param.thisObject, "l", false);
                    } catch (Throwable ignored) {}
                }
            });

            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook InputFrameView", t);
        }

        // 2. 拦截 InputframeNeuron.os(boolean)
        try {
            Class<?> inputframeNeuronCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.inputframe.InputframeNeuron",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(inputframeNeuronCls, "os", boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    param.args[0] = false;
                }
            });
        } catch (Throwable ignored) {}

        // 3. 礼物盒 (IFOutsideGiftFunction) 稳定常驻
        try {
            Class<?> giftFuncCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.rambogift.outside.IFOutsideGiftFunction",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(giftFuncCls, "isEnable", XC_MethodReplacement.returnConstant(true));

            // 拦截 rx(boolean)，强制保持开启
            XposedHelpers.findAndHookMethod(giftFuncCls, "rx", boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    param.args[0] = true;
                }
            });

            // 拦截 ix(boolean)，禁止被禁用
            XposedHelpers.findAndHookMethod(giftFuncCls, "ix", boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    param.args[0] = false;
                }
            });

            // 拦截 onRoomChange，防止房间切换时被关闭隐藏
            XposedHelpers.findAndHookMethod(giftFuncCls, "onRoomChange", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        XposedHelpers.setBooleanField(param.thisObject, "D", true);
                        XposedHelpers.setBooleanField(param.thisObject, "E", false);
                        View view = (View) XposedHelpers.getObjectField(param.thisObject, "B");
                        if (view != null) {
                            view.setVisibility(View.VISIBLE);
                        }
                    } catch (Throwable ignored) {}
                }
            });

            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook IFOutsideGiftFunction", t);
        }

        // 4. 四个小方块互动玩法 (IFInteractiveEntrancesFunction) 稳定常驻
        try {
            Class<?> interactiveCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.interactionentry.IFInteractiveEntrancesFunction",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(interactiveCls, "isEnable", XC_MethodReplacement.returnConstant(true));

            // 拦截 kx(boolean)，禁止被置为禁用状态 (I = false)
            XposedHelpers.findAndHookMethod(interactiveCls, "kx", boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    param.args[0] = false;
                }
            });

            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook IFInteractiveEntrancesFunction", t);
        }

        // 5. 快捷弹幕 (IFConvenientFunction & ConvenientRamboPortraitFunctionBiz) 稳定常驻
        try {
            Class<?> convenientCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.convenientdanmu.input.function.IFConvenientFunction",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(convenientCls, "isEnable", XC_MethodReplacement.returnConstant(true));

            // 拦截 rx(boolean)，强制保持开启显示
            XposedHelpers.findAndHookMethod(convenientCls, "rx", boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    param.args[0] = true;
                }
            });

            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook IFConvenientFunction", t);
        }

        try {
            Class<?> ramboConvenientBizCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.convenientdanmu.input.function.ConvenientRamboPortraitFunctionBiz",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(ramboConvenientBizCls, "b", XC_MethodReplacement.returnConstant(true));
            XposedHelpers.findAndHookMethod(ramboConvenientBizCls, "e", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        View a = (View) XposedHelpers.getObjectField(param.thisObject, "a");
                        if (a != null) {
                            a.setVisibility(View.VISIBLE);
                        }
                    } catch (Throwable ignored) {}
                }
            });
            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook ConvenientRamboPortraitFunctionBiz", t);
        }

        // 5.5 MultiFuncEntranceView.a(View)：精准拒绝挂载弹幕卡片推广入口 / 带货 / 手游入口，其余正规按键不受影响
        try {
            Class<?> multiCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.rambobase.functionarea.MultiFuncEntranceView",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(multiCls, "a", View.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Object v = param.args[0];
                    if (v == null) return;
                    String n = v.getClass().getName();
                    if (n.contains("DanmuCardEntry") || n.contains("RamboNewShopping") || n.contains("XHShopping")) {
                        param.setResult(null);
                    }
                }
            });
        } catch (Throwable ignored) {}

        // 6. RamboFunctionEntranceNeuron 保活兜底：确保 OutsideGiftEntranceView 始终挂载在 MultiFuncEntranceView
        try {
            Class<?> ramboNeuronCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.rambobase.papi.RamboFunctionEntranceNeuron",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(ramboNeuronCls, "NE", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        ViewGroup n = (ViewGroup) XposedHelpers.getObjectField(param.thisObject, "n");
                        if (n != null) {
                            java.util.Map<?, ?> jMap = (java.util.Map<?, ?>) XposedHelpers.getObjectField(param.thisObject, "j");
                            if (jMap != null && jMap.containsKey("bottomOutsideGift")) {
                                Object giftEntrance = jMap.get("bottomOutsideGift");
                                if (giftEntrance != null) {
                                    View giftView = (View) XposedHelpers.callMethod(giftEntrance, "k");
                                    if (giftView != null && giftView.getParent() != n) {
                                        if (giftView.getParent() instanceof ViewGroup) {
                                            ((ViewGroup) giftView.getParent()).removeView(giftView);
                                        }
                                        XposedHelpers.callMethod(n, "a", giftView);
                                        giftView.setVisibility(View.VISIBLE);
                                        DouyuLog.d(TAG, "Ensured OutsideGiftEntranceView attached to MultiFuncEntranceView");
                                    }
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    /**
     * 彻底铲除中插劣质游戏卡片广告 (AdMidRollNeuron, AdMidRollView)
     */
    private static void hookAdMidRoll(final XC_LoadPackage.LoadPackageParam lpparam) {
        hookViewToGone(lpparam, "com.douyu.module.player.p.admidroll.AdMidRollView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.admidroll.AdMidRollH5Container");
        hookViewToGone(lpparam, "com.douyu.module.player.p.admidroll.AdMidRollVideoWidget");

        try {
            Class<?> neuronCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.admidroll.AdMidRollNeuron",
                    lpparam.classLoader
            );
            for (Method m : neuronCls.getDeclaredMethods()) {
                String name = m.getName();
                if (name.equals("isEnable")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(false));
                } else if (name.equals("BE") || name.equals("FE") || name.equals("GE") ||
                        name.equals("HE") || name.equals("IE") || name.startsWith("onReceive")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook AdMidRollNeuron", t);
        }
    }

    /**
     * 彻底铲除穿山甲/PTG 原生广告与联运劣质手游大卡片（烈焰觉醒、仙逆）
     */
    private static void hookPtgAdSdk(final XC_LoadPackage.LoadPackageParam lpparam) {
        // 1. 禁用 PtgAdSdk.init
        try {
            Class<?> ptgSdkCls = XposedHelpers.findClass("com.ptg.adsdk.lib.PtgAdSdk", lpparam.classLoader);
            for (Method m : ptgSdkCls.getDeclaredMethods()) {
                if (m.getName().equals("init")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
            sHookedRules++;
        } catch (Throwable ignored) {}

        // 2. 禁用 PtgAdProxy 的所有广告拉取
        try {
            Class<?> proxyCls = XposedHelpers.findClass("com.ptg.ptgapi.PtgAdProxy", lpparam.classLoader);
            for (Method m : proxyCls.getDeclaredMethods()) {
                XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
            }
            sHookedRules++;
        } catch (Throwable ignored) {}

        // 3. 拦截 MpNativeAdLoader & MpBannerAdLoader (斗鱼 SDK 广告加载器)
        try {
            Class<?> loaderCls = XposedHelpers.findClass("com.douyu.sdk.ad2.idle.MpNativeAdLoader", lpparam.classLoader);
            for (Method m : loaderCls.getDeclaredMethods()) {
                if (m.getName().equals("a")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
        } catch (Throwable ignored) {}

        try {
            Class<?> bannerCls = XposedHelpers.findClass("com.douyu.sdk.ad2.idle.MpBannerAdLoader", lpparam.classLoader);
            for (Method m : bannerCls.getDeclaredMethods()) {
                if (m.getName().equals("a")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                }
            }
        } catch (Throwable ignored) {}

        // 4. 彻底隐藏工信部六要素下载视图、卡片布局与穿山甲组件
        hookViewToGone(lpparam, "com.douyu.sdk.ad2.view.LandingPageSixElementView");
        hookViewToGone(lpparam, "com.douyu.sdk.ad2.view.LandingPageDownloadWidgetView");
        hookViewToGone(lpparam, "com.douyu.sdk.ad2.view.LandingPageDownloadWidgetProgressBar");
        hookViewToGone(lpparam, "com.douyu.sdk.ad2.floating.ADFloatingContainer");
        hookViewToGone(lpparam, "com.douyu.module.player.p.adfloatball.mp.MpNativeAdView");
        hookViewToGone(lpparam, "com.ptg.ptgapi.widget.PtgRoundLinearLayout");
        hookViewToGone(lpparam, "com.ptg.ptgapi.widget.PtgRoundFrameLayout");
        hookViewToGone(lpparam, "com.ptg.ptgapi.component.widgets.PtgConfirmBtn");
        hookViewToGone(lpparam, "com.ptg.ptgapi.component.videoplayer.NiceVideoPlayer");
        hookViewToGone(lpparam, "com.ptg.ptgapi.component.video.PtgVideoView");

        // 5. 阻断直播间 MpNativeAd 加载并折叠其外层容器 mMpAdContainer，避免残留空白占位
        try {
            Class<?> mpNativeAdCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.player.p.adfloatball.mp.MpNativeAd",
                    lpparam.classLoader
            );
            if (mpNativeAdCls != null) {
                for (Method m : mpNativeAdCls.getDeclaredMethods()) {
                    if (m.getName().equals("h") && m.getParameterTypes().length == 5) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                try {
                                    Object container = XposedHelpers.getObjectField(param.thisObject, "a");
                                    if (container instanceof View) {
                                        collapseAdView((View) container);
                                    }
                                } catch (Throwable ignored) {}
                                param.setResult(null);
                            }
                        });
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable ignored) {}
    }

    /**
     * 彻底拔除竖屏右下角与全屏右侧活动大卡片（B区小挂件 EntriesGroup、分区活动挂件、RN小挂件等）
     * 关键设计：绝不拦截 ActiveEntryPresenter 的配置请求与分发（保持与 v18 一致），
     * 确保底栏功能区（EntranceFuncAreaConfig / EntranceDConfig）100% 正常工作！
     */
    private static void hookActiveEntryPendant(final XC_LoadPackage.LoadPackageParam lpparam) {
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.view.EntriesGroup");
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.view.Auto2LastChildScroller");
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.view.EntryWrapperView");
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.view.entry.EntryWrapperView");
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.view.ContainerViewHolder");
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.view.AlienGroupView");
        hookViewToGone(lpparam, "tv.douyu.business.partitionentries.PartitionEntriesPendant");
        hookViewToGone(lpparam, "com.douyu.module.rn.smallpendant.RnSmallPendantContainer");
        hookViewToGone(lpparam, "com.douyu.module.rn.smallpendant.RamboSmallPendantContainer");
        hookViewToGone(lpparam, "com.douyu.module.player.p.live2pendant.small.SmallPendantView");
        hookViewToGone(lpparam, "com.douyu.module.peiwan.widget.PeiwanPendantView");
        hookViewToGone(lpparam, "tv.douyu.business.anchorentry.AnchorPendantContainer");
        hookViewToGone(lpparam, "com.douyu.module.player.p.partycoming.view.PartyPendantView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.adfloatball.AdFloatBallView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.adfloatball.papi.SweepLightContainer");

        // 0. 拦截 AdFloatBallNeuron & AdFloatBallView（彻底铲除右下角残留的独立外部关闭按钮 X #7f0a1250 / 2131366480）
        try {
            Class<?> adBallNeuronCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.player.p.adfloatball.AdFloatBallNeuron",
                    lpparam.classLoader
            );
            if (adBallNeuronCls != null) {
                Set<String> blockAdBallMethods = new HashSet<>(Arrays.asList(
                        "BE", "HF", "tF", "AF", "BF", "GF", "wF", "qz", "v"
                ));
                for (Method m : adBallNeuronCls.getDeclaredMethods()) {
                    String name = m.getName();
                    if (blockAdBallMethods.contains(name) && m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                try {
                                    Object act = XposedHelpers.callMethod(param.thisObject, "lE");
                                    if (act instanceof android.app.Activity) {
                                        View outerClose = ((android.app.Activity) act).findViewById(2131366480);
                                        if (outerClose != null) {
                                            outerClose.setVisibility(View.GONE);
                                        }
                                        View ballView = ((android.app.Activity) act).findViewById(2131362050);
                                        if (ballView != null) {
                                            ballView.setVisibility(View.GONE);
                                        }
                                    }
                                } catch (Throwable ignored) {}
                                param.setResult(null);
                            }
                        });
                    } else if (name.equals("iF") && m.getReturnType() == View.class) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                try {
                                    Object act = XposedHelpers.callMethod(param.thisObject, "lE");
                                    if (act instanceof android.app.Activity) {
                                        View outerClose = ((android.app.Activity) act).findViewById(2131366480);
                                        if (outerClose != null) {
                                            outerClose.setVisibility(View.GONE);
                                        }
                                    }
                                } catch (Throwable ignored) {}
                                param.setResult(null);
                            }
                        });
                    }
                }
            }
        } catch (Throwable ignored) {}

        try {
            Class<?> adBallViewCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.player.p.adfloatball.AdFloatBallView",
                    lpparam.classLoader
            );
            if (adBallViewCls != null) {
                for (Method m : adBallViewCls.getDeclaredMethods()) {
                    String name = m.getName();
                    if ((name.equals("ug") || name.equals("Gg") || name.equals("Xg") || name.equals("Ug"))
                            && m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 0.5 拦截 ActiveEntryPresenter.h0(int)（仅阻断向 B 区 EntriesGroup 添加带 X 关闭按钮的小挂件，绝不触碰 b0/c0/d0 配置拉取，100% 保护底栏三键）
        try {
            Class<?> activePresenterCls = XposedHelpers.findClassIfExists(
                    "com.douyu.sdk.pendantframework.presenter.ActiveEntryPresenter",
                    lpparam.classLoader
            );
            if (activePresenterCls != null) {
                XposedHelpers.findAndHookMethod(activePresenterCls, "h0", int.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        try {
                            Object entriesGroup = XposedHelpers.getObjectField(param.thisObject, "c");
                            if (entriesGroup instanceof View) {
                                ((View) entriesGroup).setVisibility(View.GONE);
                            }
                        } catch (Throwable ignored) {}
                        param.setResult(null);
                    }
                });
            }
        } catch (Throwable ignored) {}

        // 1. 拦截 PartitionEntriesNeuron (负责下发 _room_activity_a_pendant_load 活动挂件与 PartitionEntriesPendant)
        try {
            Class<?> partCls = XposedHelpers.findClassIfExists(
                    "tv.douyu.business.partitionentries.PartitionEntriesNeuron",
                    lpparam.classLoader
            );
            if (partCls != null) {
                for (Method m : partCls.getDeclaredMethods()) {
                    String name = m.getName();
                    if ((name.equals("SE") || name.equals("VE") || name.equals("FE")) && m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 2. 拦截 RnSmallPendantNeuron (右侧 RN 小挂件容器神经元)
        try {
            Class<?> rnSmallCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.rn.smallpendant.RnSmallPendantNeuron",
                    lpparam.classLoader
            );
            if (rnSmallCls != null) {
                for (Method m : rnSmallCls.getDeclaredMethods()) {
                    String name = m.getName();
                    if ((name.equals("zE") || name.equals("DE")) && m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    /**
     * 弹幕卡片广告与星海带货拦截
     */
    private static void collapseAdView(final android.view.View view) {
        if (view == null) {
            return;
        }
        view.setVisibility(android.view.View.GONE);
        android.view.ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null && lp.height != 0) {
            lp.height = 0;
            view.setLayoutParams(lp);
        }
    }

    private static void hookMethodByRule(
            final XC_LoadPackage.LoadPackageParam lpparam,
            final String className,
            final String[] methodNames,
            final int[] paramCounts,
            final boolean returnFalse) {
        try {
            Class<?> cls = XposedHelpers.findClass(className, lpparam.classLoader);
            boolean hooked = false;
            for (Method m : cls.getDeclaredMethods()) {
                Class<?>[] pTypes = m.getParameterTypes();
                for (int i = 0; i < methodNames.length; i++) {
                    if (!m.getName().equals(methodNames[i]) || pTypes.length != paramCounts[i]) {
                        continue;
                    }
                    if (returnFalse) {
                        if (m.getReturnType() == boolean.class) {
                            XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(false));
                            hooked = true;
                        }
                    } else if (m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                        hooked = true;
                    }
                }
            }
            if (hooked) {
                sHookedRules++;
            }
        } catch (Throwable ignored) {}
    }

    private static void hookPortraitUnderScreenBannerAds(final XC_LoadPackage.LoadPackageParam lpparam) {
        // 7a. 竖屏屏下星海/新游/闲时广告容器 (RamboXHAnimatedAdCompatNeuron, 保留 mPkBarAndAdContainer 及 PK 条)
        try {
            final Class<?> compatCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.rambobase.papi.RamboXHAnimatedAdCompatNeuron",
                    lpparam.classLoader);
            boolean hooked = false;
            for (Method m : compatCls.getDeclaredMethods()) {
                String name = m.getName();
                Class<?>[] pTypes = m.getParameterTypes();
                if (name.equals("Ol") && pTypes.length == 1 && m.getReturnType() == void.class) {
                    XposedBridge.hookMethod(m, new de.robv.android.xposed.XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (param.args != null && param.args.length > 0 && param.args[0] instanceof android.view.View) {
                                collapseAdView(((android.view.View) param.args[0]).findViewById(2131375830));
                            }
                        }
                    });
                    hooked = true;
                } else if (name.equals("SE") && pTypes.length == 1 && m.getReturnType() == boolean.class) {
                    XposedBridge.hookMethod(m, new XC_MethodReplacement() {
                        @Override
                        protected Object replaceHookedMethod(MethodHookParam param) {
                            try {
                                Object act = XposedHelpers.callMethod(param.thisObject, "lE");
                                if (act instanceof android.app.Activity) {
                                    collapseAdView(((android.app.Activity) act).findViewById(2131375830));
                                }
                            } catch (Throwable ignored) {}
                            return false;
                        }
                    });
                    hooked = true;
                } else if (name.equals("FE") && pTypes.length == 1 && m.getReturnType() == boolean.class) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(false));
                    hooked = true;
                } else if ((name.equals("TE") || name.equals("QE")) && pTypes.length == 0 && m.getReturnType() == void.class) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    hooked = true;
                } else if (name.equals("WE") && pTypes.length == 1 && pTypes[0] == int.class && m.getReturnType() == void.class) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    hooked = true;
                }
            }
            if (hooked) {
                sHookedRules++;
                DouyuLog.d("AdBlockHook", "已拦截竖屏屏下星海横幅容器 RamboXHAnimatedAdCompatNeuron");
            }
        } catch (Throwable ignored) {}

        // 7b. 屏下通用广告横幅视图及 Presenter (XHCommonPlayerBannerView2, NewGamePlayerAdPresenter)
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.commonbanner.XHCommonPlayerBannerView2");
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.animatedad.widget.commonbanner.XHCommonPlayerBannerView2",
                new String[]{"W7", "ya"},
                new int[]{6, 1},
                false);
        try {
            Class<?> presenterCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.animatedad.widget.commonbanner.NewGamePlayerAdPresenter",
                    lpparam.classLoader);
            boolean hooked = false;
            for (Method m : presenterCls.getDeclaredMethods()) {
                String name = m.getName();
                Class<?>[] pTypes = m.getParameterTypes();
                if (name.equals("a") && pTypes.length == 1
                        && pTypes[0].getName().endsWith("XHCommonBannerDataBundle")
                        && m.getReturnType() == void.class) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    hooked = true;
                } else if (name.equals("a0") && pTypes.length == 1 && m.getReturnType() == boolean.class) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(false));
                    hooked = true;
                } else if (name.equals("Z") && pTypes.length == 3 && m.getReturnType() == void.class) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    hooked = true;
                }
            }
            if (hooked) {
                sHookedRules++;
            }
        } catch (Throwable ignored) {}

        // 7c. 星海广告定时刷新与 ViewHolder 分发 (PlayerAnimatedADNeuron, BizPresenter, ViewHolder)
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.animatedad.PlayerAnimatedADNeuron",
                new String[]{"KE"},
                new int[]{0},
                false);
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.animatedad.PlayerAnimatedADBizPresenter",
                new String[]{"I"},
                new int[]{0},
                false);
        try {
            Class<?> vhCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.animatedad.PlayerAnimatedADViewHolder",
                    lpparam.classLoader);
            boolean hooked = false;
            for (Method m : vhCls.getDeclaredMethods()) {
                String name = m.getName();
                Class<?>[] pTypes = m.getParameterTypes();
                if (m.getReturnType() != void.class) {
                    continue;
                }
                if (name.equals("b") && pTypes.length == 1 && pTypes[0].getName().endsWith("XHCommonBannerDataBundle")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    hooked = true;
                } else if (name.equals("f") && pTypes.length == 1 && pTypes[0].getName().endsWith("StarSeaInfo")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    hooked = true;
                } else if (name.equals("g1") && pTypes.length == 3) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    hooked = true;
                }
            }
            if (hooked) {
                sHookedRules++;
            }
        } catch (Throwable ignored) {}

        // 7d. Tab 上方推广横幅/挂件 (AboveTabView, AboveTabMixView, PlayerAnimatedADWidgetV1Controller)
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.v1.entrance.widget.AboveTabView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.v1.entrance.widget.AboveTabMixView");
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.animatedad.widget.v1.entrance.widget.AboveTabView",
                new String[]{"ng"},
                new int[]{1},
                false);
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.animatedad.widget.v1.entrance.widget.AboveTabMixView",
                new String[]{"ng"},
                new int[]{1},
                false);
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.animatedad.widget.v1.entrance.PlayerAnimatedADWidgetV1Controller",
                new String[]{"d", "o", "BB", "yo"},
                new int[]{1, 0, 1, 1},
                false);
        try {
            Class<?> v1Cls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.animatedad.widget.v1.entrance.PlayerAnimatedADWidgetV1Controller",
                    lpparam.classLoader);
            for (Method m : v1Cls.getDeclaredMethods()) {
                if (m.getName().equals("U8") && m.getParameterTypes().length == 1) {
                    XposedBridge.hookMethod(m, new de.robv.android.xposed.XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            Object res = param.getResult();
                            if (res instanceof android.view.View) {
                                collapseAdView((android.view.View) res);
                            }
                        }
                    });
                }
            }
        } catch (Throwable ignored) {}

        // 7e. 激燃时刻/弹幕区顶部激励广告 (AdExcitingTimeNeuron, AdExcitingTimePresenter, AdExcitingTimeView)
        hookViewToGone(lpparam, "com.douyu.sdk.ad.douyu.room.view.AdExcitingTimeView");
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.advideo.addanmu.AdExcitingTimeNeuron",
                new String[]{"EE", "onReceiveExcitingTimeAd", "onReceiveExcitingTimeMockAd"},
                new int[]{1, 1, 1},
                false);
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.advideo.addanmu.base.AdExcitingTimePresenter",
                new String[]{"d"},
                new int[]{0},
                false);

        // 7f. 弹幕区游戏入口与悬浮球、官方图文广告 (AdImgEnterWidget, AdFloatBall, OfficeDanmuAdNeuron)
        hookMethodByRule(
                lpparam,
                "com.douyu.live.p.adimg.AdImgEnterWidget",
                new String[]{"A", "H"},
                new int[]{0, 0},
                true);
        hookViewToGone(lpparam, "com.douyu.module.player.p.adfloatball.AdFloatBallView");
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.adfloatball.AdFloatBallNeuron",
                new String[]{"tF"},
                new int[]{3},
                false);
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.officead.OfficeDanmuAdNeuron",
                new String[]{"BE", "IE"},
                new int[]{1, 0},
                false);
        hookMethodByRule(
                lpparam,
                "com.douyu.module.player.p.officead.OfficeDanmuAdNeuron",
                new String[]{"EE"},
                new int[]{1},
                true);
    }

    private static void hookAnimatedAdAndDanmuCard(final XC_LoadPackage.LoadPackageParam lpparam) {
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.danmucard.DanmuCardWidgetContainer");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.danmucard.DanmuCardIconWidget");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.danmucard.DanmuCardWidget");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.danmucard.DanmuCardVideoWidget");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.propmall.DanmuCardPropMallWidget");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.danmucard.DanmuCardEntryAnimatedView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.shopping.XHShoppingEntryView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.shopping.XHShoppingEntryViewNew");
        hookViewToGone(lpparam, "com.douyu.module.player.p.animatedad.widget.shopping.XHShoppingWidget");

        try {
            Class<?> ctrlCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.animatedad.widget.danmucard.DanmuCardViewController",
                    lpparam.classLoader
            );
            // 标记 n (mIsManualClose) = true
            XposedBridge.hookAllConstructors(ctrlCls, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    try {
                        XposedHelpers.setStaticBooleanField(ctrlCls, "n", true);
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    /**
     * 斗鱼小店带货视图与底栏粉色小手提袋拦截（强保快捷弹幕、四个小方块互动玩法、黄色礼物盒）
     */
    private static void hookRamboNewShopping(final XC_LoadPackage.LoadPackageParam lpparam) {
        hookViewToGone(lpparam, "com.douyu.module.player.p.rambonewshopping.view.RamboNewShoppingEntry");
        hookViewToGone(lpparam, "com.douyu.module.player.p.rambonewshopping.view.RamboNewShoppingEntryView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.rambonewshopping.view.RamboNewShoppingWidget");

        try {
            Class<?> neuronCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.rambonewshopping.RamboShoppingNeuron",
                    lpparam.classLoader
            );
            for (Method m : neuronCls.getDeclaredMethods()) {
                if (m.getName().equals("isEnable")) {
                    XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(false));
                }
            }
        } catch (Throwable ignored) {}

        // 精准阻断底栏粉色小手提袋 (bottomShopping) 注册，彻底清除手提袋同时绝不影响其他任何正规功能
        try {
            Class<?> ramboNeuronCls = XposedHelpers.findClass(
                    "com.douyu.module.player.p.rambobase.papi.RamboFunctionEntranceNeuron",
                    lpparam.classLoader
            );
            Class<?> absEntranceCls = XposedHelpers.findClass(
                    "com.douyu.api.player.bean.AbsFuncAreaEntranceView",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(ramboNeuronCls, "OE", absEntranceCls, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Object entrance = param.args[0];
                    if (entrance != null) {
                        try {
                            String key = (String) XposedHelpers.getObjectField(entrance, "e");
                            String clsName = entrance.getClass().getName();
                            if ((key != null && (key.toLowerCase().contains("shop") || key.toLowerCase().contains("goods") || key.toLowerCase().contains("bag") || key.toLowerCase().contains("game")))
                                    || clsName.contains("Shopping")) {
                                param.setResult(null); // 精准阻断带货手提袋与手游推广入口挂载
                                DouyuLog.d(TAG, "Blocked bottom shopping/game entrance: key=" + key + ", class=" + clsName);
                            }
                        } catch (Throwable ignored) {}
                    }
                }
            });
            sHookedRules++;
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook RamboFunctionEntranceNeuron.OE", t);
        }
    }

    /**
     * 竖屏右下角与全屏右侧 A 区大挂件拦截 (BigPendantView & BigPendantViewPager)
     * 8.2.1.0 真实包名: com.douyu.sdk.pendantframework.big.BigPendantView
     */
    private static void hookBigPendant(final XC_LoadPackage.LoadPackageParam lpparam) {
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.big.BigPendantView");
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.big.BigPendantViewPager");
        hookViewToGone(lpparam, "com.douyu.sdk.pendantframework.big.IEDotIndicator");
        hookViewToGone(lpparam, "com.douyu.module.player.p.pendant.BigPendantView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.pendant.BigPendantWidget");
        // 右下角 a_func_container 道具集市/带货推广大卡片（容易呈现为空白深灰卡片 + X 按钮占位）
        hookViewToGone(lpparam, "com.douyu.module.player.p.propmarket.rambo.view.RamboPropMarketView");
        hookViewToGone(lpparam, "com.douyu.module.player.p.propmarket.view.AbsPropMarketPendent");
        hookViewToGone(lpparam, "com.douyu.module.player.p.propmarket.view.LandPropMarketPendent");
        hookViewToGone(lpparam, "com.douyu.module.player.p.propmarket.view.PortPropMarketPendent");

        // 拦截 RamboPropMarketNeuron 向 a_func_container 挂载道具推广卡片，彻底释放右下角占位与聊天区宽度
        try {
            Class<?> propMarketNeuronCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.player.p.propmarket.rambo.RamboPropMarketNeuron",
                    lpparam.classLoader
            );
            if (propMarketNeuronCls != null) {
                for (Method m : propMarketNeuronCls.getDeclaredMethods()) {
                    String name = m.getName();
                    if ((name.equals("PE") || name.equals("SE") || name.equals("UE")) && m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable ignored) {}

        // 拦截 BigPendantView 添加子视图和显示的方法 (d, e, f, g, setList, m, u)
        try {
            Class<?> bigCls = XposedHelpers.findClassIfExists(
                    "com.douyu.sdk.pendantframework.big.BigPendantView",
                    lpparam.classLoader
            );
            if (bigCls != null) {
                Set<String> blockMethods = new HashSet<>(Arrays.asList(
                        "d", "e", "f", "g", "setList", "m", "u", "v"
                ));
                for (Method m : bigCls.getDeclaredMethods()) {
                    if (blockMethods.contains(m.getName()) && m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                if (param.thisObject instanceof View) {
                                    ((View) param.thisObject).setVisibility(View.GONE);
                                }
                                param.setResult(null);
                            }
                        });
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 拦截 BigPendantView$ListPagerAdapter，使其永远为空
        try {
            Class<?> adapterCls = XposedHelpers.findClassIfExists(
                    "com.douyu.sdk.pendantframework.big.BigPendantView$ListPagerAdapter",
                    lpparam.classLoader
            );
            if (adapterCls != null) {
                XposedHelpers.findAndHookMethod(adapterCls, "getCount", XC_MethodReplacement.returnConstant(0));
                XposedHelpers.findAndHookMethod(adapterCls, "l", XC_MethodReplacement.returnConstant(0));
                for (Method m : adapterCls.getDeclaredMethods()) {
                    String name = m.getName();
                    if ((name.equals("h") || name.equals("i") || name.equals("q")) && m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 拦截 BigPendantNeuron（控制竖屏右下角与全屏右侧的斗鱼活动RN广告 + 斗鱼语音厅RN广告 + 小挂件）
        try {
            Class<?> neuronCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.player.p.bigpendant.BigPendantNeuron",
                    lpparam.classLoader
            );
            if (neuronCls != null) {
                // KE() 检查 BizSwitchKey.RAMBO_PENDENT，Hq() 检查横屏小挂件是否显示
                try {
                    XposedHelpers.findAndHookMethod(neuronCls, "KE", XC_MethodReplacement.returnConstant(false));
                } catch (Throwable ignored) {}
                try {
                    XposedHelpers.findAndHookMethod(neuronCls, "Hq", XC_MethodReplacement.returnConstant(false));
                } catch (Throwable ignored) {}
                try {
                    XposedHelpers.findAndHookMethod(neuronCls, "OE", XC_MethodReplacement.returnConstant(0));
                } catch (Throwable ignored) {}

                Set<String> blockNeuronMethods = new HashSet<>(Arrays.asList(
                        "UE", "VE", "JE", "XE", "TE", "SE", "hF", "gF", "fF", "mF", "nF", "lF", "dF"
                ));
                for (Method m : neuronCls.getDeclaredMethods()) {
                    if (blockNeuronMethods.contains(m.getName()) && m.getReturnType() == void.class) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                // 若传入了 root view (UE/VE)，把其中的大挂件和小挂件容器全部隐藏
                                if (param.args != null && param.args.length == 1 && param.args[0] instanceof View) {
                                    View root = (View) param.args[0];
                                    int[] ids = new int[]{2131363024, 2131363022, 2131384870, 2131366480, 2131362050};
                                    for (int id : ids) {
                                        View v = root.findViewById(id);
                                        if (v != null) {
                                            v.setVisibility(View.GONE);
                                        }
                                    }
                                }
                                String[] viewFields = new String[]{"k", "l", "m", "n", "q", "r"};
                                for (String f : viewFields) {
                                    try {
                                        Object vObj = XposedHelpers.getObjectField(param.thisObject, f);
                                        if (vObj instanceof View) {
                                            ((View) vObj).setVisibility(View.GONE);
                                        }
                                    } catch (Throwable ignored) {}
                                }
                                param.setResult(null);
                            }
                        });
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    /**
     * 部落活动挂件拦截（彻底铲除横屏/全屏「三团联动」卡片大挂件）
     */
    private static void hookTribePendant(final XC_LoadPackage.LoadPackageParam lpparam) {
        // 8.2.1.0 实际包名 (com.douyu.live.p.tribe)
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.pendant.TribeUserPendant");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.pendant.TribeCallingFlagView");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.TribeEntryView");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.TribeWelcomeBanner");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.guide.TribeGuideTipView");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.guide.TribeGuideTipLandView");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.guide.TribeGuideTipBaseView");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.TribeAnchorWrapper");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.TribeUserWrapper");
        hookViewToGone(lpparam, "com.douyu.live.p.tribe.view.TribeBaseWrapper");

        // 兼容旧版/备用包名
        hookViewToGone(lpparam, "com.douyu.module.player.p.tribe.view.TribeUserPendant");
        hookViewToGone(lpparam, "com.douyu.module.player.p.tribe.view.TribeCallingFlagView");
    }

    /**
     * 杂项广告与悬浮球拦截
     */
    private static void hookMiscAdFunctions(final XC_LoadPackage.LoadPackageParam lpparam) {
        String[] adFunctions = new String[]{
                "com.douyu.module.player.p.commercialad.IFCommercialADFunction",
                "com.douyu.module.player.p.gameprop.IFGamePropFunction",
                "com.douyu.module.player.p.redpacket.IFRedPacketFunction",
                "com.douyu.module.player.p.roomlottery.IFRoomLotteryFunction",
                "com.douyu.module.player.p.treasurebox.IFTreasureBoxFunction"
        };
        for (String funcClsName : adFunctions) {
            try {
                Class<?> cls = XposedHelpers.findClass(funcClsName, lpparam.classLoader);
                XposedHelpers.findAndHookMethod(cls, "isEnable", XC_MethodReplacement.returnConstant(false));
            } catch (Throwable ignored) {}
        }
    }

    /**
     * 最安全稳健的 View 隐藏：
     * 1. 构造函数直接置为 View.GONE
     * 2. 拦截 setVisibility(int)：外部无论设为 VISIBLE 还是其他，强制覆盖为 View.GONE
     * 3. 拦截 onMeasure(int, int)：调用 setMeasuredDimension(0, 0) 并阻断测量，尺寸恒为 0x0
     * 绝对不修改 View 树结构，绝不抛任何异常，永久隐形
     */
    private static void hookViewToGone(XC_LoadPackage.LoadPackageParam lpparam, String className) {
        try {
            Class<?> cls = XposedHelpers.findClassIfExists(className, lpparam.classLoader);
            if (cls == null || !View.class.isAssignableFrom(cls)) return;

            // 1. 构造函数直接置为 GONE
            XposedBridge.hookAllConstructors(cls, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (param.thisObject instanceof View) {
                        ((View) param.thisObject).setVisibility(View.GONE);
                    }
                }
            });

            // 2. setVisibility
            try {
                XposedHelpers.findAndHookMethod(cls, "setVisibility", int.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        param.args[0] = View.GONE;
                    }
                });
            } catch (Throwable ignored) {}

            // 3. onMeasure
            try {
                XposedHelpers.findAndHookMethod(cls, "onMeasure", int.class, int.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        try {
                            XposedHelpers.callMethod(param.thisObject, "setMeasuredDimension", 0, 0);
                        } catch (Throwable ignored) {}
                        param.setResult(null);
                    }
                });
            } catch (Throwable ignored) {}

            sDisabledViews++;
        } catch (Throwable ignored) {}
    }

    /**
     * 彻底铲除发现页（推荐流）、首页双列流、动态页等信息流广告卡片
     * 1. 禁用 AdFactory.e 阻断官方广告 View 创建
     * 2. 彻底隐藏 AdShadowRoomCardView, NewHomeAdShadowRoomCardView, AdDynamicCardView 等官方卡片
     * 3. 动态页广告关注推荐卡片直接置为 GONE 并折叠
     * 4. 深度递归扫描检测广告标记（类名、角标 ImageView 0x7f0a0154、文本含“广告”标签等），自动无缝折叠
     * 5. 精确覆盖通用 RecyclerView.Adapter 及各类具体业务 Adapter
     */
    /**
     * 彻底铲除首页（推荐流）、动态页等信息流广告卡片
     * 从【数据源层】+【Adapter 转换层】+【视图渲染层】三位一体根治：
     * 1. 首页推荐流：在 NewHomeRecDataFactory$Companion.a 中直接移除广告 item，彻底消除 GridLayoutManager 留下的黑色空块
     * 2. 动态流：在 FeedListWarpData 与 DynamicAdItem 中彻底剔除广告与推广项，阻断语音厅等广告卡片
     * 3. 兜底视图检测：拦截折叠所有广告视图组件
     */
    private static void hookFeedAds(final XC_LoadPackage.LoadPackageParam lpparam) {
        // 0. 阻断官方 AdFactory 生产任何广告 View，并在请求源头返回无广告错误码 (ErrorCode.b = 321001)
        // 避免业务层拿到 AdBean 后提前创建外层占位容器或网格项，而 AdFactory.e 返回 null 导致空白广告占位
        try {
            Class<?> adFactoryCls = XposedHelpers.findClassIfExists("com.douyu.sdk.ad.common.AdFactory", lpparam.classLoader);
            Class<?> adListCallbackCls = XposedHelpers.findClassIfExists("com.douyu.sdk.ad.callback.AdListCallback", lpparam.classLoader);
            if (adFactoryCls != null) {
                Set<String> requestMethods = new HashSet<>(Arrays.asList("i", "j", "k", "y", "z"));
                for (Method m : adFactoryCls.getDeclaredMethods()) {
                    String mName = m.getName();
                    if (mName.equals("e")) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(null));
                    } else if (adListCallbackCls != null && requestMethods.contains(mName)) {
                        Class<?>[] pTypes = m.getParameterTypes();
                        if (pTypes.length > 0 && adListCallbackCls.isAssignableFrom(pTypes[pTypes.length - 1])) {
                            XposedBridge.hookMethod(m, new XC_MethodHook() {
                                @Override
                                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                    Object cb = param.args[param.args.length - 1];
                                    if (cb != null) {
                                        try {
                                            XposedHelpers.callMethod(cb, "a", 321001);
                                        } catch (Throwable ignored) {}
                                    }
                                    param.setResult(null);
                                }
                            });
                        }
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable ignored) {}

        // 0.2 阻断直播间官方广告总管理器 RoomAdManager.g，直接回调无广告 (null, false) 彻底消除直播间空白占位
        try {
            Class<?> roomAdMgrCls = XposedHelpers.findClassIfExists(
                    "com.douyu.sdk.ad.douyu.room.RoomAdManager",
                    lpparam.classLoader
            );
            if (roomAdMgrCls != null) {
                for (Method m : roomAdMgrCls.getDeclaredMethods()) {
                    if (m.getName().equals("g") && m.getParameterTypes().length == 7) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                Object cb = param.args[6];
                                if (cb != null) {
                                    try {
                                        XposedHelpers.callMethod(cb, "a", (Object) null, false);
                                    } catch (Throwable ignored) {}
                                }
                                param.setResult(null);
                            }
                        });
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable ignored) {}

        // 0.5 【核心修复：关注页直播列表数据源层彻底禁用广告注入，保证双列网格紧密补位】
        try {
            Class<?> liveFollowVmCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.follow.p.live.page.myfollow.tab.LiveFollowTabViewModel",
                    lpparam.classLoader
            );
            if (liveFollowVmCls != null) {
                XposedHelpers.findAndHookMethod(
                        liveFollowVmCls,
                        "h0",
                        XC_MethodReplacement.returnConstant(java.util.Collections.emptyList())
                );
                sHookedRules++;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook LiveFollowTabViewModel.h0", t);
        }

        try {
            Class<?> followAdPatchKtCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.follow.p.live.biz.ad.FollowDataADPatchKt",
                    lpparam.classLoader
            );
            if (followAdPatchKtCls != null) {
                for (Method m : followAdPatchKtCls.getDeclaredMethods()) {
                    if ((m.getName().equals("d") || m.getName().equals("j")) && m.getParameterTypes().length == 0) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.returnConstant(java.util.Collections.emptyList()));
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook FollowDataADPatchKt", t);
        }

        try {
            Class<?> liveFollowFragCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.follow.p.live.page.myfollow.tab.LiveFollowFragment",
                    lpparam.classLoader
            );
            if (liveFollowFragCls != null) {
                XposedHelpers.findAndHookMethod(liveFollowFragCls, "QC", List.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        if (!(param.args[0] instanceof List)) return;
                        List<?> raw = (List<?>) param.args[0];
                        boolean hasAd = false;
                        for (Object item : raw) {
                            if (isFollowAdDataItem(item)) {
                                hasAd = true;
                                break;
                            }
                        }
                        if (hasAd) {
                            java.util.ArrayList<Object> filtered = new java.util.ArrayList<>(raw.size());
                            for (Object item : raw) {
                                if (!isFollowAdDataItem(item)) {
                                    filtered.add(item);
                                }
                            }
                            param.args[0] = filtered;
                            DouyuLog.d(TAG, "Filtered follow ad items in LiveFollowFragment.QC: " + raw.size() + " -> " + filtered.size());
                        }
                    }
                });
                sHookedRules++;
            }
        } catch (Throwable ignored) {}

        // 1. 【核心修复：首页推荐流数据源层剔除广告】
        // 在数据工厂转换 NewHomeRecContentList 时直接从列表剔除广告 item，
        // 从而让 GridLayoutManager 接收到的数据集完全没有广告，网格卡片紧密平铺，彻底根除黑色背景大空洞！
        try {
            Class<?> recFactoryCompanionCls = XposedHelpers.findClassIfExists(
                    "com.douyu.list.p.newhome.tabs.rec.data.NewHomeRecDataFactory$Companion",
                    lpparam.classLoader
            );
            if (recFactoryCompanionCls != null) {
                XC_MethodHook filterRecHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        Object recContentList = param.getResult();
                        if (recContentList == null && param.args.length > 0) {
                            recContentList = param.args[0];
                        }
                        if (recContentList == null) return;

                        // 过滤普通推荐双列卡片流 recContent
                        try {
                            List<?> recContent = (List<?>) XposedHelpers.callMethod(recContentList, "getRecContent");
                            if (recContent != null) {
                                java.util.Iterator<?> it = recContent.iterator();
                                while (it.hasNext()) {
                                    Object item = it.next();
                                    if (item == null) continue;
                                    Integer type = (Integer) XposedHelpers.callMethod(item, "getType");
                                    Object localAd = XposedHelpers.callMethod(item, "getLocalAd");
                                    String ad = (String) XposedHelpers.callMethod(item, "getAd");
                                    // type == 2 (NewHomeRecDataType.AD) 或包含 ad 数据
                                    if ((type != null && type == 2) || localAd != null || (!TextUtils.isEmpty(ad) && !"{}".equals(ad.trim()))) {
                                        it.remove();
                                    }
                                }
                            }
                        } catch (Throwable t) {
                            Log.w(TAG, "Failed to filter recContent", t);
                        }

                        // 过滤大播放器/Banner流 recCard（含 cardBanner 内部广告轮播项）
                        try {
                            List<?> recCard = (List<?>) XposedHelpers.callMethod(recContentList, "getRecCard");
                            if (recCard != null) {
                                java.util.Iterator<?> it = recCard.iterator();
                                while (it.hasNext()) {
                                    Object item = it.next();
                                    if (item == null) continue;
                                    Integer type = (Integer) XposedHelpers.callMethod(item, "getType");
                                    Object localAd = XposedHelpers.callMethod(item, "getLocalAd");
                                    String ad = (String) XposedHelpers.callMethod(item, "getAd");
                                    if ((type != null && type == 2) || localAd != null || (!TextUtils.isEmpty(ad) && !"{}".equals(ad.trim()))) {
                                        it.remove();
                                        continue;
                                    }
                                    // 过滤 Banner 轮播卡片内部的广告 BannerItem，若剔除后为空则整张卡片移除
                                    try {
                                        List<?> cardBanner = (List<?>) XposedHelpers.callMethod(item, "getCardBanner");
                                        if (cardBanner != null && !cardBanner.isEmpty()) {
                                            boolean removedBannerAd = false;
                                            java.util.Iterator<?> bit = cardBanner.iterator();
                                            while (bit.hasNext()) {
                                                Object bItem = bit.next();
                                                if (bItem == null) continue;
                                                Object localAdBean = XposedHelpers.callMethod(bItem, "getLocalAdBean");
                                                String bAd = (String) XposedHelpers.callMethod(bItem, "getAd");
                                                if (localAdBean != null || (!TextUtils.isEmpty(bAd) && !"{}".equals(bAd.trim()))) {
                                                    bit.remove();
                                                    removedBannerAd = true;
                                                }
                                            }
                                            if (removedBannerAd && cardBanner.isEmpty()) {
                                                it.remove();
                                            }
                                        }
                                    } catch (Throwable ignored) {}
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                };

                for (Method m : recFactoryCompanionCls.getDeclaredMethods()) {
                    if (m.getName().equals("a")) {
                        XposedBridge.hookMethod(m, filterRecHook);
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook NewHomeRecDataFactory$Companion", t);
        }

        // 1.5 【NPE 兜底】防止其他路径进入 BannerHolderAd 时因 AdFactory.e -> null 导致 getAdVideoController() 空指针闪退
        try {
            Class<?> bannerHolderAdCls = XposedHelpers.findClassIfExists(
                    "com.douyu.list.p.newhome.tabs.rec.items.banner.BannerHolderAd",
                    lpparam.classLoader
            );
            if (bannerHolderAdCls != null) {
                for (Method m : bannerHolderAdCls.getDeclaredMethods()) {
                    if (m.getName().equals("f") && m.getParameterTypes().length == 2) {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                                try {
                                    Object adView = XposedHelpers.getObjectField(param.thisObject, "d");
                                    if (adView == null || XposedHelpers.callMethod(adView, "getAdVideoController") == null) {
                                        if (adView instanceof View) {
                                            ((View) adView).setVisibility(View.GONE);
                                        }
                                        param.setResult(null);
                                    }
                                } catch (Throwable ignored) {
                                    param.setResult(null);
                                }
                            }
                        });
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable ignored) {}

        // 2. 【核心修复：动态页关注流数据源层彻底剔除广告与推广】
        // 动态页由 FeedListWarpData 加载，包含 DynamicAdItem（渲染语音厅、游戏联运等推广卡片）
        try {
            Class<?> feedListWarpCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.yuba2.dynamic.hometab.follow.bean.FeedListWarpData",
                    lpparam.classLoader
            );
            if (feedListWarpCls != null) {
                XC_MethodHook filterFeedHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        List<?> list = (List<?>) param.getResult();
                        if (list != null) {
                            java.util.Iterator<?> it = list.iterator();
                            while (it.hasNext()) {
                                Object item = it.next();
                                if (item == null) continue;
                                try {
                                    Object type = XposedHelpers.callMethod(item, "getType");
                                    Object card = XposedHelpers.callMethod(item, "getCard");
                                    String typeStr = type != null ? type.toString() : "";
                                    String cardCls = card != null ? card.getClass().getName() : "";
                                    if (typeStr.contains("AD") || cardCls.contains("AdBean") || cardCls.contains("Advert")
                                            || cardCls.contains("RecommendFollow")) {
                                        it.remove();
                                    }
                                } catch (Throwable ignored) {}
                            }
                        }
                    }
                };

                for (Method m : feedListWarpCls.getDeclaredMethods()) {
                    if (m.getName().equals("a") || m.getName().equals("getFeedList")) {
                        XposedBridge.hookMethod(m, filterFeedHook);
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook FeedListWarpData", t);
        }

        // 3. 拦截 DynamicAdItem.isTargetData，彻底让动态广告条目失效
        try {
            Class<?> dynamicAdItemCls = XposedHelpers.findClassIfExists(
                    "com.douyu.module.yuba2.dynamic.hometab.follow.item.DynamicAdItem",
                    lpparam.classLoader
            );
            if (dynamicAdItemCls != null) {
                XposedHelpers.findAndHookMethod(dynamicAdItemCls, "isTargetData", Object.class,
                        XC_MethodReplacement.returnConstant(false));
                sHookedRules++;
            }
        } catch (Throwable ignored) {}

        // 4. 拦截鱼吧动态流广告 BaseMainDynamicAdvertItem
        try {
            Class<?> ybAdvertCls = XposedHelpers.findClassIfExists(
                    "com.douyu.yuba.adapter.item.main.BaseMainDynamicAdvertItem",
                    lpparam.classLoader
            );
            if (ybAdvertCls != null) {
                for (Method m : ybAdvertCls.getDeclaredMethods()) {
                    if (m.getName().equals("k") || m.getName().equals("g")) {
                        XposedBridge.hookMethod(m, XC_MethodReplacement.DO_NOTHING);
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 5. 底层拦截并折叠所有官方信息流、动态与直播间广告卡片 View 类
        String[] adViewClasses = new String[]{
                "com.douyu.sdk.ad.douyu.view.AdShadowRoomCardView",
                "com.douyu.sdk.ad.douyu.view.NewHomeAdShadowRoomCardView",
                "com.douyu.sdk.ad.douyu.view.TailCateAdShadowRoomCardView",
                "com.douyu.sdk.ad.douyu.view.AdDynamicCardView",
                "com.douyu.sdk.ad.douyu.view.AdRoomSelectedView",
                "com.douyu.sdk.ad.douyu.view.AdFollowFakeRoomView",
                "com.douyu.sdk.ad.douyu.view.AdLiveFlowView",
                "com.douyu.sdk.ad.douyu.view.AdLiveFlowView16To9",
                "com.douyu.sdk.ad.douyu.view.AdLiveFlowView16To9ForFollow",
                "com.douyu.sdk.ad.douyu.view.AdNativeView",
                "com.douyu.sdk.ad.douyu.view.AdNative2View",
                "com.douyu.sdk.ad.douyu.view.AdTextView",
                "com.douyu.sdk.ad.douyu.view.AdImgView",
                "com.douyu.sdk.ad.douyu.view.AdFlowView",
                "com.douyu.sdk.ad.douyu.view.AdBannerView",
                "com.douyu.sdk.ad.douyu.view.AdBannerBView",
                "com.douyu.sdk.ad.douyu.view.AdCustomBannerView",
                "com.douyu.sdk.ad.douyu.view.CloseRoomAdView",
                "com.douyu.module.player.p.liveclose.rambo.widget.CloseRoomAdViewFullscreen",
                "com.douyu.sdk.ad.douyu.room.view.AdBizSuptView",
                "com.douyu.sdk.ad.douyu.room.view.AdLiveView",
                "com.douyu.sdk.ad.douyu.room.view.AdBrandView",
                "com.douyu.sdk.ad.douyu.room.view.AdSysMsgView",
                "com.douyu.sdk.ad.douyu.room.view.AdVivoView",
                "com.douyu.sdk.ad.douyu.view.DyIAdView",
                "com.douyu.sdk.ad.AdView",
                "com.douyu.module.yuba2.dynamic.common.card.view.FollowRecommendFollowUserCardView"
        };
        for (String adViewCls : adViewClasses) {
            hookViewToGone(lpparam, adViewCls);
        }

        // 6. 通用 RecyclerView.Adapter.bindViewHolder 绑定后检测广告标识并隐藏 (渲染层兜底防线)
        try {
            Class<?> adapterCls = XposedHelpers.findClassIfExists("androidx.recyclerview.widget.RecyclerView$Adapter", lpparam.classLoader);
            if (adapterCls == null) {
                adapterCls = XposedHelpers.findClassIfExists("androidx.recyclerview.widget.RecyclerView.Adapter", lpparam.classLoader);
            }
            if (adapterCls != null) {
                XC_MethodHook bindHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        if (param.thisObject != null) {
                            String adapterName = param.thisObject.getClass().getName();
                            if (adapterName.contains(".listchat") || adapterName.contains(".danmu") || adapterName.contains(".rambogift")) {
                                return;
                            }
                        }
                        if (param.args.length > 0 && param.args[0] != null) {
                            try {
                                View itemView = (View) XposedHelpers.getObjectField(param.args[0], "itemView");
                                if (itemView != null) {
                                    handleAdItemView(itemView);
                                }
                            } catch (Throwable ignored) {}
                        }
                    }
                };

                for (Method m : adapterCls.getDeclaredMethods()) {
                    if (m.getName().equals("bindViewHolder") && !java.lang.reflect.Modifier.isAbstract(m.getModifiers())) {
                        XposedBridge.hookMethod(m, bindHook);
                    }
                }
                sHookedRules++;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook RecyclerView.Adapter.bindViewHolder", t);
        }

        // 注：DYMultiTypeAdapter 与 DynamicFeedAdapter 均继承自 RecyclerView.Adapter，
        // 已被上方 RecyclerView$Adapter.bindViewHolder 统一覆盖，不再重复 Hook onBindViewHolder 避免双重遍历。
    }

    private static boolean isFollowAdDataItem(Object item) {
        if (item == null) return false;
        String clsName = item.getClass().getName();
        if (clsName.endsWith("LiveFollowAdData") || clsName.contains("AdBean")) {
            return true;
        }
        if (clsName.endsWith("WrapperModel")) {
            try {
                int type = (Integer) XposedHelpers.callMethod(item, "getType");
                if (type == 100201) {
                    return true;
                }
            } catch (Throwable ignored) {}
        }
        return false;
    }

    // 仅在主线程访问，无需 Collections.synchronizedMap 锁开销
    private static final java.util.Map<View, int[]> sCollapsedAdViewParams =
            new java.util.WeakHashMap<View, int[]>();

    private static void handleAdItemView(final View itemView) {
        if (itemView == null || android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            return;
        }
        try {
            boolean isAd = isAdItem(itemView, 0);

            if (isAd) {
                boolean changed = false;
                if (itemView.getVisibility() != View.GONE) {
                    itemView.setVisibility(View.GONE);
                    changed = true;
                }
                ViewGroup.LayoutParams lp = itemView.getLayoutParams();
                if (lp != null && (lp.width != 0 || lp.height != 0)) {
                    if (!sCollapsedAdViewParams.containsKey(itemView)) {
                        sCollapsedAdViewParams.put(itemView, new int[]{lp.width, lp.height});
                    }
                    lp.width = 0;
                    lp.height = 0;
                    changed = true;
                }
                // 避免在 RecyclerView.onLayout() 期间同步调用 setLayoutParams() 触发 requestLayout() 重入
                if (changed && itemView.isAttachedToWindow() && !itemView.isInLayout()) {
                    itemView.post(new Runnable() {
                        @Override
                        public void run() {
                            if (itemView.isAttachedToWindow() && !itemView.isInLayout()) {
                                itemView.requestLayout();
                            }
                        }
                    });
                }
            } else {
                // 仅当该 itemView 之前被本模块作为广告折叠过时，在复用时精准还原其原始尺寸与可见性
                int[] origSize = sCollapsedAdViewParams.remove(itemView);
                if (origSize != null) {
                    boolean changed = false;
                    if (itemView.getVisibility() != View.VISIBLE) {
                        itemView.setVisibility(View.VISIBLE);
                        changed = true;
                    }
                    ViewGroup.LayoutParams lp = itemView.getLayoutParams();
                    if (lp != null && (lp.width != origSize[0] || lp.height != origSize[1])) {
                        lp.width = origSize[0];
                        lp.height = origSize[1];
                        changed = true;
                    }
                    if (changed && itemView.isAttachedToWindow() && !itemView.isInLayout()) {
                        itemView.post(new Runnable() {
                            @Override
                            public void run() {
                                if (itemView.isAttachedToWindow() && !itemView.isInLayout()) {
                                    itemView.requestLayout();
                                }
                            }
                        });
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    /**
     * 多维深度检测是否为广告卡片：
     * 1. 类名检测：AdShadowRoomCardView, NewHomeAdShadowRoomCardView, AdDynamicCardView, AdView, DyIAdView 等
     * 2. 广告 ID 检测：tv_ad (0x7f0a3492), tv_ad_close (0x7f0a3493), 右上角广告标 (0x7f0a0154 / id/im)
     * 3. 标签文字检测：任意可见 TextView 文本为“广告”、“推广”或以“广告”开头
     */
    private static boolean isAdItem(View v, int depth) {
        if (v == null || depth > 8) return false;
        // 跳过已被隐藏的子树（depth == 0 的根 itemView 不能跳过，防止被本模块折叠过的复用 View 漏检）
        if (depth > 0 && v.getVisibility() == View.GONE) return false;

        String clsName = v.getClass().getName();
        if (clsName.contains("AdShadowRoomCardView")
                || clsName.contains("NewHomeAdShadowRoomCardView")
                || clsName.contains("TailCateAdShadowRoomCardView")
                || clsName.contains("AdDynamicCardView")
                || clsName.contains("AdRoomSelectedView")
                || clsName.contains("AdFollowFakeRoomView")
                || clsName.contains("AdLiveFlowView")
                || clsName.contains("AdNativeView")
                || clsName.contains("AdNative2View")
                || clsName.contains("AdTextView")
                || clsName.contains("AdBizSuptView")
                || clsName.contains("AdLiveView")
                || clsName.contains("AdBrandView")
                || clsName.contains("AdSysMsgView")
                || clsName.contains("CloseRoomAdView")
                || clsName.contains("AdFlowView")
                || clsName.contains("PtgRound")
                || clsName.contains("DyIAdView")
                || (clsName.endsWith(".AdView") && clsName.contains("douyu"))
                || clsName.contains("FollowRecommendFollowUser")) {
            return true;
        }

        int id = v.getId();
        if (id == 0x7f0a3492 || id == 0x7f0a3493 || id == 0x7f0a0154) {
            return true;
        }

        if (v instanceof android.widget.TextView) {
            CharSequence cs = ((android.widget.TextView) v).getText();
            if (cs != null) {
                String txt = cs.toString().trim();
                if ("广告".equals(txt) || "推广".equals(txt)
                        || (txt.startsWith("广告") && txt.length() <= 6)
                        || (txt.startsWith("推广") && txt.length() <= 6)) {
                    return true;
                }
            }
        }

        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            int childCount = vg.getChildCount();
            for (int i = 0; i < childCount; i++) {
                if (isAdItem(vg.getChildAt(i), depth + 1)) {
                    return true;
                }
            }
        }

        return false;
    }
}
