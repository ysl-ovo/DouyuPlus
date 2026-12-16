package io.github.ysl_ovo.douyuplus.hooks;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.ysl_ovo.douyuplus.BuildConfig;
import io.github.ysl_ovo.douyuplus.DouyuLog;
import io.github.ysl_ovo.douyuplus.DouyuPlusConfig;
import io.github.ysl_ovo.douyuplus.views.DouyuPlusIconDrawable;
import io.github.ysl_ovo.douyuplus.views.SettingsDialog;
import io.github.ysl_ovo.douyuplus.views.SettingsTheme;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

/**
 * 斗鱼Plus (DouyuPlus) 设置入口与面板管理：
 * 1. 【首要入口】在「我的」页面顶部「签到」按钮（日历图标）的右侧，注入专属绘制的矢量齿轮+加号图标；
 *    避开页面上滑时昵称移至顶栏产生的文字重合，享有充足安全间距；
 * 2. 【兼容入口】在「设置」页面 (SetupActivity) 顶部保留独立条目；
 * 点击均弹出分组卡片化、适配深浅色模式的斗鱼Plus设置面板。
 */
public class SettingsHook {
    private static final String TAG = "DouyuPlus_Settings";
    private static final String TAG_TOPBAR_ENTRY = "douyuplus_topbar_entry";
    private static final String TAG_SETTINGS_ENTRY = "douyuplus_settings_entry";
    private static final String TAG_ENTRY_ICON = "douyuplus_entry_icon";
    private static final String TAG_ENTRY_TITLE = "douyuplus_entry_title";
    private static final String TAG_ENTRY_SUB = "douyuplus_sub_tv";
    private static final int SETUP_FIRST_ITEM_ID = 2131368119;

    private static volatile ClassLoader sAppClassLoader;

    public static void hook(final XC_LoadPackage.LoadPackageParam lpparam) {
        sAppClassLoader = lpparam.classLoader;
        hookSetupActivity(lpparam);
        hookUserCenterTopBar(lpparam);
    }

    /**
     * 1. 注入「我的」页面顶栏入口 (位于顶部「签到」按钮右侧)
     */
    private static void hookUserCenterTopBar(final XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> topBarCls = XposedHelpers.findClass(
                    "com.douyu.module.yuba2.usercenter.topbar.UserCenterTopBarView",
                    lpparam.classLoader
            );

            // 监听 UserCenterTopBarView 构造完成
            for (Constructor<?> ctor : topBarCls.getDeclaredConstructors()) {
                XposedBridge.hookMethod(ctor, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        injectUserCenterTopBarEntry(param.thisObject, lpparam.classLoader);
                    }
                });
            }

            // 监听 Z() 初始化
            try {
                XposedHelpers.findAndHookMethod(topBarCls, "Z", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        injectUserCenterTopBarEntry(param.thisObject, lpparam.classLoader);
                    }
                });
            } catch (Throwable ignored) {}

            // 主题/暗色模式联动更新
            XC_MethodHook themeHook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    updateTopBarEntryTheme(param.thisObject, lpparam.classLoader);
                }
            };
            try {
                XposedHelpers.findAndHookMethod(topBarCls, "R", themeHook);
                XposedHelpers.findAndHookMethod(topBarCls, "o0", themeHook);
                XposedHelpers.findAndHookMethod(topBarCls, "p0", boolean.class, themeHook);
            } catch (Throwable ignored) {}

            Log.i(TAG, "Hooked UserCenterTopBarView successfully");
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook UserCenterTopBarView", t);
        }

        // 双重保障：监听 UserCenterFragment.onViewCreated
        try {
            Class<?> ucFragCls = XposedHelpers.findClass(
                    "com.douyu.module.yuba2.usercenter.UserCenterFragment",
                    lpparam.classLoader
            );
            XposedHelpers.findAndHookMethod(ucFragCls, "onViewCreated", View.class, Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    View root = (View) param.args[0];
                    if (root != null) {
                        View signAnchorView = root.findViewById(2131370637); // layoutUcenterTopbarOwnerLeft
                        if (signAnchorView == null) {
                            signAnchorView = root.findViewById(2131366442); // flUcenterTopbarOwnerSign
                        }
                        if (signAnchorView != null && signAnchorView.getParent() instanceof ViewGroup) {
                            ViewGroup container = (ViewGroup) signAnchorView.getParent();
                            injectTopBarButton(container, signAnchorView, lpparam.classLoader);
                        }
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private static void injectUserCenterTopBarEntry(final Object topBarObj, final ClassLoader classLoader) {
        if (topBarObj == null) return;
        try {
            View signAnchorView = null;
            ViewGroup container = null;

            // 策略 1: 从字段 d / mTopBarBinding (Yb2UserCenterTopBar2Binding) 中获取
            Object binding = null;
            for (String fieldName : new String[]{"d", "mTopBarBinding"}) {
                try {
                    binding = XposedHelpers.getObjectField(topBarObj, fieldName);
                    if (binding != null) break;
                } catch (Throwable ignored) {}
            }
            if (binding == null) {
                for (Field f : topBarObj.getClass().getDeclaredFields()) {
                    f.setAccessible(true);
                    Object val = f.get(topBarObj);
                    if (val != null && val.getClass().getName().contains("TopBar")) {
                        binding = val;
                        break;
                    }
                }
            }

            if (binding != null) {
                // binding.m: layoutUcenterTopbarOwnerLeft (ID 2131370637)
                // binding.b: flUcenterTopbarOwnerSign (ID 2131366442)
                for (String mField : new String[]{"m", "layoutUcenterTopbarOwnerLeft", "b", "flUcenterTopbarOwnerSign"}) {
                    try {
                        signAnchorView = (View) XposedHelpers.getObjectField(binding, mField);
                        if (signAnchorView != null) break;
                    } catch (Throwable ignored) {}
                }

                if (signAnchorView == null) {
                    try {
                        View root = (View) XposedHelpers.callMethod(binding, "getRoot");
                        if (root != null) {
                            signAnchorView = root.findViewById(2131370637);
                            if (signAnchorView == null) {
                                signAnchorView = root.findViewById(2131366442);
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }

            // 策略 2: 从 rootBinding (字段 b) 中查找
            if (signAnchorView == null) {
                try {
                    Object rootBinding = XposedHelpers.getObjectField(topBarObj, "b");
                    if (rootBinding != null) {
                        View root = (View) XposedHelpers.callMethod(rootBinding, "getRoot");
                        if (root != null) {
                            signAnchorView = root.findViewById(2131370637);
                            if (signAnchorView == null) {
                                signAnchorView = root.findViewById(2131366442);
                            }
                        }
                    }
                } catch (Throwable ignored) {}
            }

            if (signAnchorView != null && signAnchorView.getParent() instanceof ViewGroup) {
                container = (ViewGroup) signAnchorView.getParent();
                injectTopBarButton(container, signAnchorView, classLoader);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed in injectUserCenterTopBarEntry", t);
        }
    }

    private static void injectTopBarButton(final ViewGroup container, final View signAnchorView, final ClassLoader classLoader) {
        if (container == null || signAnchorView == null) return;
        if (container.findViewWithTag(TAG_TOPBAR_ENTRY) != null) {
            return;
        }

        // 确保 signAnchorView 拥有有效 ID 以便约束
        if (signAnchorView.getId() == View.NO_ID) {
            signAnchorView.setId(View.generateViewId());
        }

        final Context ctx = container.getContext();
        DouyuPlusConfig.init(ctx);
        final float density = ctx.getResources().getDisplayMetrics().density;

        ImageView plusBtn = new ImageView(ctx);
        plusBtn.setTag(TAG_TOPBAR_ENTRY);
        plusBtn.setContentDescription("斗鱼Plus 设置");

        final DouyuPlusIconDrawable drawable = new DouyuPlusIconDrawable();
        boolean isDark = SettingsTheme.isDarkMode(ctx, classLoader);
        drawable.setIconColor(isDark ? Color.parseColor("#DDDDDD") : Color.parseColor("#333333"));
        plusBtn.setImageDrawable(drawable);

        // 原生无边界圆形水波纹点击反馈
        TypedValue outValue = new TypedValue();
        if (ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)) {
            plusBtn.setBackgroundResource(outValue.resourceId);
        }

        int pad = (int) (4 * density);
        plusBtn.setPadding(pad, pad, pad, pad);
        plusBtn.setClickable(true);
        plusBtn.setFocusable(true);

        try {
            int sizePx = (int) (28 * density);
            Class<?> lpCls = XposedHelpers.findClass("androidx.constraintlayout.widget.ConstraintLayout$LayoutParams", classLoader);
            ViewGroup.LayoutParams lp = (ViewGroup.LayoutParams) lpCls.getConstructor(int.class, int.class).newInstance(sizePx, sizePx);

            XposedHelpers.setIntField(lp, "topToTop", 0); // PARENT_ID (0)
            XposedHelpers.setIntField(lp, "bottomToBottom", 0); // PARENT_ID (0)
            XposedHelpers.setIntField(lp, "startToEnd", signAnchorView.getId());
            ((ViewGroup.MarginLayoutParams) lp).setMarginStart((int) (12 * density));

            plusBtn.setLayoutParams(lp);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to create ConstraintLayout.LayoutParams via reflection", t);
            return;
        }

        plusBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Activity act = getActivity(v.getContext());
                if (act != null) {
                    showDouyuPlusSettingsDialog(act, null);
                }
            }
        });

        container.addView(plusBtn);
        DouyuLog.d(TAG, "Injected DouyuPlus settings icon into '我的' topbar");
    }

    private static void updateTopBarEntryTheme(final Object topBarObj, final ClassLoader classLoader) {
        if (topBarObj == null) return;
        try {
            ViewGroup container = null;
            Object binding = null;
            for (String fieldName : new String[]{"d", "mTopBarBinding"}) {
                try {
                    binding = XposedHelpers.getObjectField(topBarObj, fieldName);
                    if (binding != null) break;
                } catch (Throwable ignored) {}
            }
            if (binding != null) {
                for (String kField : new String[]{"k", "layoutUcenterTopbar"}) {
                    try {
                        container = (ViewGroup) XposedHelpers.getObjectField(binding, kField);
                        if (container != null) break;
                    } catch (Throwable ignored) {}
                }
            }
            if (container != null) {
                View entry = container.findViewWithTag(TAG_TOPBAR_ENTRY);
                if (entry instanceof ImageView) {
                    Drawable d = ((ImageView) entry).getDrawable();
                    if (d instanceof DouyuPlusIconDrawable) {
                        boolean isDark = SettingsTheme.isDarkMode(container.getContext(), classLoader);
                        ((DouyuPlusIconDrawable) d).setIconColor(isDark ? Color.parseColor("#DDDDDD") : Color.parseColor("#333333"));
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static Activity getActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    /**
     * 2. 注入「设置」页面 (SetupActivity) 顶部条目
     */
    private static void hookSetupActivity(final XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> setupActCls = XposedHelpers.findClass(
                    "com.douyu.module.settings.activity.SetupActivity",
                    lpparam.classLoader
            );

            XposedHelpers.findAndHookMethod(setupActCls, "onCreate", Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    final Activity act = (Activity) param.thisObject;
                    DouyuPlusConfig.init(act);

                    try {
                        View firstItem = act.findViewById(SETUP_FIRST_ITEM_ID);
                        if (firstItem != null && firstItem.getParent() instanceof ViewGroup) {
                            ViewGroup container = (ViewGroup) firstItem.getParent();
                            if (container.findViewWithTag(TAG_SETTINGS_ENTRY) != null) {
                                return;
                            }

                            View entryView = createDouyuPlusEntryView(act, lpparam.classLoader, firstItem);
                            entryView.setTag(TAG_SETTINGS_ENTRY);
                            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    SettingsTheme.dp(act, 54)
                            );
                            lp.topMargin = SettingsTheme.dp(act, 8);
                            lp.bottomMargin = SettingsTheme.dp(act, 8);
                            container.addView(entryView, 0, lp);
                            DouyuLog.d(TAG, "Injected DouyuPlus settings entry into SetupActivity");
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "Failed to inject DouyuPlus entry view into SetupActivity", t);
                    }
                }
            });

            // 返回设置页或页内切换主题后同步更新条目配色与已启数量
            try {
                XposedHelpers.findAndHookMethod(setupActCls, "onResume", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        Activity act = (Activity) param.thisObject;
                        View firstItem = act.findViewById(SETUP_FIRST_ITEM_ID);
                        if (firstItem != null && firstItem.getParent() instanceof ViewGroup) {
                            ViewGroup container = (ViewGroup) firstItem.getParent();
                            View entryView = container.findViewWithTag(TAG_SETTINGS_ENTRY);
                            if (entryView != null) {
                                applyEntryTheme(entryView, act, lpparam.classLoader, firstItem);
                            }
                        }
                    }
                });
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            Log.w(TAG, "Failed to hook SetupActivity", t);
        }
    }

    private static View createDouyuPlusEntryView(final Activity activity, final ClassLoader classLoader, final View firstItem) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        int padH = SettingsTheme.dp(activity, 16);
        layout.setPadding(padH, 0, padH, 0);
        layout.setClickable(true);
        layout.setFocusable(true);

        ImageView iconIv = new ImageView(activity);
        iconIv.setTag(TAG_ENTRY_ICON);
        iconIv.setImageDrawable(new DouyuPlusIconDrawable());
        int iconSize = SettingsTheme.dp(activity, 20);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.rightMargin = SettingsTheme.dp(activity, 10);
        layout.addView(iconIv, iconLp);

        TextView titleTv = new TextView(activity);
        titleTv.setTag(TAG_ENTRY_TITLE);
        titleTv.setText("斗鱼Plus 设置");
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        layout.addView(titleTv, lp);

        final TextView subTv = new TextView(activity);
        subTv.setTag(TAG_ENTRY_SUB);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        layout.addView(subTv);

        applyEntryTheme(layout, activity, classLoader, firstItem);

        layout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDouyuPlusSettingsDialog(activity, subTv);
            }
        });
        return layout;
    }

    private static void applyEntryTheme(View entryView, Activity activity, ClassLoader classLoader, View firstItem) {
        if (entryView == null || activity == null) return;
        boolean isDark = SettingsTheme.isDarkMode(activity, classLoader);
        SettingsTheme.Palette p = SettingsTheme.of(isDark);

        int bgColor = resolveHostItemBgColor(firstItem, p.entryRowBg);
        entryView.setBackground(SettingsTheme.rippleWithBackground(new ColorDrawable(bgColor), p.ripple));

        View iconView = entryView.findViewWithTag(TAG_ENTRY_ICON);
        if (iconView instanceof ImageView) {
            Drawable d = ((ImageView) iconView).getDrawable();
            if (d instanceof DouyuPlusIconDrawable) {
                ((DouyuPlusIconDrawable) d).setIconColor(p.accent);
            }
        }

        View titleView = entryView.findViewWithTag(TAG_ENTRY_TITLE);
        if (titleView instanceof TextView) {
            ((TextView) titleView).setTextColor(p.textPrimary);
        }

        View subView = entryView.findViewWithTag(TAG_ENTRY_SUB);
        if (subView instanceof TextView) {
            TextView subTv = (TextView) subView;
            subTv.setText(getEntrySubtitleText(activity));
            subTv.setTextColor(p.accent);
        }
    }

    private static int resolveHostItemBgColor(View hostItem, int fallbackColor) {
        if (hostItem != null) {
            Drawable bg = hostItem.getBackground();
            if (bg instanceof ColorDrawable) {
                int color = ((ColorDrawable) bg).getColor();
                if (Color.alpha(color) > 0) {
                    return color;
                }
            }
        }
        return fallbackColor;
    }

    private static String getEntrySubtitleText(Context context) {
        int enabledCount = countEnabledFeatures(context);
        return "v" + BuildConfig.VERSION_NAME + " · 已启 " + enabledCount + " 项 ›";
    }

    private static int countEnabledFeatures(Context ctx) {
        int count = 0;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_PAD_MODE, false)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_HOME_FOLLOW_TAB, true)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_HIDE_BOTTOM_PLUS, DouyuPlusConfig.DEFAULT_HIDE_BOTTOM_PLUS)) count++;
        if (DouyuPlusConfig.getAutoQualityMode(ctx) != DouyuPlusConfig.AUTO_QUALITY_OFF) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_AUTO_SWITCH_LINE, DouyuPlusConfig.DEFAULT_AUTO_SWITCH_LINE)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_AI_STRENGTHEN, true)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_DANMU_CLEAN, true)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_DANMU_MERGE, true)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_DANMU_SUFFIX, true)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_ADD_ONE_NO_CD, true)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_AD_BLOCK, true)) count++;
        if (DouyuPlusConfig.isEnabled(ctx, DouyuPlusConfig.KEY_PERFORMANCE, true)) count++;
        return count;
    }

    public static void showDouyuPlusSettingsDialog(final Activity activity, final TextView subTv) {
        if (activity == null || activity.isFinishing()) return;
        ClassLoader cl = sAppClassLoader != null ? sAppClassLoader : activity.getClassLoader();
        SettingsDialog.show(activity, cl, new Runnable() {
            @Override
            public void run() {
                if (subTv != null) {
                    subTv.setText(getEntrySubtitleText(activity));
                }
            }
        });
    }
}
