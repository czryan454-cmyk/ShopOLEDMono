package com.neeraj.shopoled;

import android.app.Activity;
import android.app.Application;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.BlendModeColorFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowInsetsController;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.TextView;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class ShopOledHook implements IXposedHookLoadPackage {

    private static final String TAG = "[ShopOLEDMono] ";

    private static final String PKG_AMAZON   = "in.amazon.mShop.android.shopping";
    private static final String PKG_FLIPKART = "com.flipkart.android";

    private static final int OLED_BLACK     = 0xFF000000;
    private static final int CARD_BG        = 0xFF0C0C0C;
    private static final int TEXT_PRIMARY   = 0xFFF2F2F2;
    private static final int TEXT_SECONDARY = 0xFFB8B8B8;
    private static final int TEXT_ON_BRIGHT = 0xFF0F1111;
    private static final int ICON_LIGHT     = 0xFFE6E6E6;

    private static final int ICON_KEEP      = 1;
    private static final int ICON_DARK_MONO = 2;

    private static final int[][] COMMON_STATES = new int[][]{
            new int[]{-android.R.attr.state_enabled},
            new int[]{android.R.attr.state_checked},
            new int[]{android.R.attr.state_selected},
            new int[]{android.R.attr.state_activated},
            new int[]{android.R.attr.state_pressed},
            new int[]{android.R.attr.state_focused},
            new int[]{}
    };

    // Live ColorBlendr monochrome accent ramp
    private static volatile int sAccentLight     = 0xFFD4D4D4;
    private static volatile int sAccentMid       = 0xFFA8A8A8;
    private static volatile int sAccentBoxBorder = 0xFF444444;

    private static volatile boolean sNightMode         = true;
    private static volatile boolean sIsAmazon          = false;
    private static volatile boolean sIsFlipkart        = false;
    private static volatile boolean sInPaymentActivity = false;

    private static volatile float sDensity = 3.0f;
    private static volatile int   sDp1     = 3;
    private static volatile int   sScreenW = 1440;
    private static volatile int   sScreenH = 3088;

    private static final AtomicInteger sHooksOk       = new AtomicInteger(0);
    private static final AtomicInteger sHooksFail     = new AtomicInteger(0);
    private static final AtomicBoolean sLoggedNative  = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedRn      = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedIcon    = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedWebView = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedJs      = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedErr     = new AtomicBoolean(false);

    private static final ThreadLocal<Boolean> sInOurEvalJs     = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> sInBrightSurface = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> sInInternalSet   = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> sInIconSample    = new ThreadLocal<>();
    private static final ThreadLocal<Integer> sSurfaceDrawDepth = new ThreadLocal<>();

    private static final Map<Drawable, Integer> sDrawableOrigBg =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Drawable, Boolean> sDrawableRoundedCard =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Drawable, Boolean> sPatchedGrad =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Drawable, Integer> sIconClassCache =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final WeakHashMap<WebView, Long> sLastInjectMs = new WeakHashMap<>();

    private static final Set<Class<?>> sHookedWebClients =
            Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<Class<?>> sHookedChromeClients =
            Collections.newSetFromMap(new ConcurrentHashMap<>());

    // UI-thread-only reusable scratch objects (zero per-frame allocations)
    private static final RectF sBorderRect = new RectF();
    private static final RectF sPathBounds = new RectF();
    private static final Paint sBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final PorterDuffColorFilter sLightIconFilter =
            new PorterDuffColorFilter(ICON_LIGHT, PorterDuff.Mode.SRC_IN);

    private static Bitmap sSampleBitmap;
    private static Canvas sSampleCanvas;
    private static final int[] sSamplePixels = new int[16 * 16];

    private static Method sWebViewEvalJsMethod;
    private static XC_MethodHook sClientInjectHook;
    private static XC_MethodHook sChromeProgressHook;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        final String pkg = lpparam.packageName;
        final String proc = lpparam.processName != null ? lpparam.processName : pkg;

        if (!PKG_AMAZON.equals(pkg) && !PKG_FLIPKART.equals(pkg)) return;
        if (!proc.equals(pkg)) return;

        sIsAmazon   = PKG_AMAZON.equals(pkg);
        sIsFlipkart = PKG_FLIPKART.equals(pkg);

        loadColorBlendrAccents();
        initMetricsAndPaints();

        hookLifecycleAndBars();
        hookNativeSurfacesAndGradients(lpparam.classLoader);
        hookReactNativeAndObfuscatedDrawables(lpparam.classLoader);
        hookReadableTextAndDarkIcons();
        hookShopWebViews();

        XposedBridge.log(TAG + "v1.1 active in " + proc
                + " (ok=" + sHooksOk.get() + " fail=" + sHooksFail.get()
                + " accent=" + hexRgb(sAccentLight)
                + " border=" + hexRgb(sAccentBoxBorder) + ")");
    }

    private static void initMetricsAndPaints() {
        try {
            DisplayMetrics dm = Resources.getSystem().getDisplayMetrics();
            sDensity = dm.density;
            sDp1 = Math.max(2, Math.round(sDensity));
            if (dm.widthPixels > 0) sScreenW = dm.widthPixels;
            if (dm.heightPixels > 0) sScreenH = dm.heightPixels;
        } catch (Throwable ignored) {
            sDensity = 3.0f;
            sDp1 = 3;
        }
        sBorderPaint.setStyle(Paint.Style.STROKE);
        sBorderPaint.setStrokeWidth(sDp1);
        sBorderPaint.setColor(sAccentBoxBorder);
    }

    private static void loadColorBlendrAccents() {
        try {
            Resources sys = Resources.getSystem();
            sAccentLight = toMonochrome(sys.getColor(android.R.color.system_accent1_200, null), 0xFFD4D4D4);
            sAccentMid   = toMonochrome(sys.getColor(android.R.color.system_accent1_300, null), 0xFFA8A8A8);
            int rawBorder = toMonochrome(sys.getColor(android.R.color.system_accent1_600, null), 0xFF444444);
            int by = rawBorder & 0xFF;
            if (by < 0x3A) by = 0x3C;
            else if (by > 0x4E) by = 0x48;
            sAccentBoxBorder = 0xFF000000 | (by << 16) | (by << 8) | by;
        } catch (Throwable ignored) {}
    }

    private static int toMonochrome(int color, int fallback) {
        int r = (color >>> 16) & 0xFF;
        int g = (color >>> 8) & 0xFF;
        int b = color & 0xFF;
        int y = (299 * r + 587 * g + 114 * b) / 1000;
        if (y <= 0 || y >= 255) return fallback;
        return 0xFF000000 | (y << 16) | (y << 8) | y;
    }

    private static void safeHookMethod(Class<?> cls, String name, Object... paramsAndCb) {
        try {
            XposedHelpers.findAndHookMethod(cls, name, paramsAndCb);
            sHooksOk.incrementAndGet();
        } catch (Throwable t) {
            sHooksFail.incrementAndGet();
            XposedBridge.log(TAG + "WARN hook failed: " + cls.getSimpleName() + "." + name + " -> " + t.getClass().getSimpleName());
        }
    }

    private static void safeHookCtor(Class<?> cls, Object... paramsAndCb) {
        try {
            XposedHelpers.findAndHookConstructor(cls, paramsAndCb);
            sHooksOk.incrementAndGet();
        } catch (Throwable t) {
            sHooksFail.incrementAndGet();
            XposedBridge.log(TAG + "WARN ctor failed: " + cls.getSimpleName() + " -> " + t.getClass().getSimpleName());
        }
    }

    private static void safeHookIfDeclared(Class<?> cls, String name, Class<?>[] params, XC_MethodHook hook) {
        if (cls == null) return;
        try {
            Method m = cls.getDeclaredMethod(name, params);
            XposedBridge.hookMethod(m, hook);
            sHooksOk.incrementAndGet();
        } catch (Throwable ignored) {}
    }

    private static void safeHookAllIfPresent(Class<?> cls, String name, XC_MethodHook hook) {
        if (cls == null) return;
        try {
            Set<?> u = XposedBridge.hookAllMethods(cls, name, hook);
            if (u != null && !u.isEmpty()) sHooksOk.incrementAndGet();
        } catch (Throwable ignored) {}
    }

    private static boolean active() {
        return sNightMode && !sInPaymentActivity && !Boolean.TRUE.equals(sInIconSample.get());
    }

    private static boolean inSurfaceDraw() {
        Integer d = sSurfaceDrawDepth.get();
        return d != null && d > 0;
    }

    private static void pushSurfaceDraw() {
        Integer d = sSurfaceDrawDepth.get();
        sSurfaceDrawDepth.set(d == null ? 1 : (d + 1));
    }

    private static void popSurfaceDraw() {
        Integer d = sSurfaceDrawDepth.get();
        if (d == null || d <= 1) sSurfaceDrawDepth.remove();
        else sSurfaceDrawDepth.set(d - 1);
    }

    private static void syncNightMode(Context ctx) {
        if (ctx == null) return;
        try {
            UiModeManager umm = (UiModeManager) ctx.getSystemService(Context.UI_MODE_SERVICE);
            if (umm != null) sNightMode = (umm.getNightMode() != UiModeManager.MODE_NIGHT_NO);
        } catch (Throwable ignored) {
            sNightMode = true;
        }
    }

    private static boolean isPaymentActivity(String clsName) {
        if (clsName == null) return false;
        String n = clsName.toLowerCase();
        return n.contains("juspay")
                || n.contains("payu")
                || n.contains("threeds")
                || n.contains("3ds")
                || n.contains("hyperactivity")
                || n.contains("godel")
                || n.contains("npci")
                || n.contains("upi")
                || n.contains("razorpay")
                || n.contains("billdesk")
                || n.contains("payment")
                || n.contains("amazonpay");
    }

    // -------------------------------------------------------------------------
    // Color Classification & Contrast-Safe Remapping
    // -------------------------------------------------------------------------
    private static int luma(int c) {
        int r = (c >>> 16) & 0xFF;
        int g = (c >>> 8) & 0xFF;
        int b = c & 0xFF;
        return (299 * r + 587 * g + 114 * b) / 1000;
    }

    private static int satDelta(int c) {
        int r = (c >>> 16) & 0xFF;
        int g = (c >>> 8) & 0xFF;
        int b = c & 0xFF;
        int max = (r >= g) ? Math.max(r, b) : Math.max(g, b);
        int min = (r <= g) ? Math.min(r, b) : Math.min(g, b);
        return max - min;
    }

    // Bright yellow/orange CTA buttons (#FFD814, #FFA41C, #FFC200 -> satDelta >= 150)
    private static boolean isBrightSaturatedCta(int c) {
        if ((c >>> 24) < 180) return false;
        int r = (c >>> 16) & 0xFF;
        int g = (c >>> 8) & 0xFF;
        int b = c & 0xFF;
        return luma(c) >= 160 && satDelta(c) >= 145 && r > 200 && g >= 120 && b < 110;
    }

    // Light neutrals (#FFF, #F1F3F6, #EAEDED) + pastel peach/mint/blue header washes (#EAB98D, #D5F1F3, #E8F0FE)
    private static boolean isLightOrPastelSurface(int c) {
        if ((c >>> 24) < 35) return false;
        if (isBrightSaturatedCta(c)) return false;
        int y = luma(c);
        int d = satDelta(c);
        if (y >= 170 && d <= 36) return true;
        return y >= 165 && d <= 130;
    }

    private static boolean isDarkChromeOrBrandHeader(int c) {
        if ((c >>> 24) < 180) return false;
        int r = (c >>> 16) & 0xFF;
        int g = (c >>> 8) & 0xFF;
        int b = c & 0xFF;
        int y = luma(c);
        int d = satDelta(c);
        // Dark grey chrome (#1F1F1F, #202124, #282828)
        if (y > 4 && y <= 48 && d <= 18) return true;
        // Amazon dark slate/navy headers (#131921, #232F3E, #37475A)
        if (sIsAmazon && y >= 14 && y <= 78 && b >= g && g >= r && (b - r) <= 46) return true;
        // Flipkart header blue (#0C73EB, #2874F0, #1565C0, #2A55E5)
        return sIsFlipkart && b >= 180 && r <= 75 && g >= 65 && g <= 165;
    }

    private static int remapSurfaceColor(int color, boolean isCard) {
        final int alpha = color & 0xFF000000;
        if (alpha == 0) return color;
        if (isBrightSaturatedCta(color)) return color;

        int out = color;
        if (isLightOrPastelSurface(color) || isDarkChromeOrBrandHeader(color)) {
            out = alpha | ((isCard ? CARD_BG : OLED_BLACK) & 0x00FFFFFF);
        }

        if (out != color && sLoggedNative.compareAndSet(false, true)) {
            XposedBridge.log(TAG + "native surface remap (" + hexRgb(color) + " -> " + hexRgb(out) + ")");
        }
        return out;
    }

    private static int remapTextColor(int color, boolean onBrightButton) {
        final int alpha = color & 0xFF000000;
        if (alpha == 0) return color;
        int y = luma(color);
        int d = satDelta(color);

        if (onBrightButton) {
            return (y >= 120) ? (alpha | (TEXT_ON_BRIGHT & 0x00FFFFFF)) : color;
        }
        if (y >= 142) return color;

        if (d <= 30) {
            if (y <= 64) return alpha | (TEXT_PRIMARY & 0x00FFFFFF);
            return alpha | (TEXT_SECONDARY & 0x00FFFFFF);
        }

        // Lift dark semantic colors (green stock, red price, blue/teal links) while keeping hue
        int r = (color >>> 16) & 0xFF;
        int g = (color >>> 8) & 0xFF;
        int b = color & 0xFF;
        float boost = (y < 20) ? 3.2f : Math.min(3.2f, 170.0f / (float) y);
        int nr = Math.min(255, Math.round(r * boost + 40));
        int ng = Math.min(255, Math.round(g * boost + 40));
        int nb = Math.min(255, Math.round(b * boost + 40));
        return alpha | (nr << 16) | (ng << 8) | nb;
    }

    private static int remapIconTint(int color) {
        final int alpha = color & 0xFF000000;
        if (alpha == 0) return color;
        int y = luma(color);
        int d = satDelta(color);
        if (y <= 112 && d <= 28) {
            return alpha | (ICON_LIGHT & 0x00FFFFFF);
        }
        return color;
    }

    private static ColorStateList remapSurfaceCsl(ColorStateList csl, boolean isCard) {
        if (csl == null) return null;
        if (!csl.isStateful()) {
            int orig = csl.getDefaultColor();
            int m = remapSurfaceColor(orig, isCard);
            return (m != orig) ? ColorStateList.valueOf(m) : csl;
        }
        int def = csl.getDefaultColor();
        int[] out = new int[COMMON_STATES.length];
        boolean changed = false;
        for (int i = 0; i < COMMON_STATES.length; i++) {
            int o = csl.getColorForState(COMMON_STATES[i], def);
            int m = remapSurfaceColor(o, isCard);
            out[i] = m;
            if (m != o) changed = true;
        }
        return changed ? new ColorStateList(COMMON_STATES, out) : csl;
    }

    private static ColorStateList remapTextCsl(ColorStateList csl, boolean onBrightButton) {
        if (csl == null) return null;
        if (!csl.isStateful()) {
            int orig = csl.getDefaultColor();
            int m = remapTextColor(orig, onBrightButton);
            return (m != orig) ? ColorStateList.valueOf(m) : csl;
        }
        int def = csl.getDefaultColor();
        int[] out = new int[COMMON_STATES.length];
        boolean changed = false;
        for (int i = 0; i < COMMON_STATES.length; i++) {
            int o = csl.getColorForState(COMMON_STATES[i], def);
            int m = remapTextColor(o, onBrightButton);
            out[i] = m;
            if (m != o) changed = true;
        }
        return changed ? new ColorStateList(COMMON_STATES, out) : csl;
    }

    private static ColorStateList remapIconCsl(ColorStateList csl) {
        if (csl == null) return null;
        if (!csl.isStateful()) {
            int orig = csl.getDefaultColor();
            int m = remapIconTint(orig);
            return (m != orig) ? ColorStateList.valueOf(m) : csl;
        }
        int def = csl.getDefaultColor();
        int[] out = new int[COMMON_STATES.length];
        boolean changed = false;
        for (int i = 0; i < COMMON_STATES.length; i++) {
            int o = csl.getColorForState(COMMON_STATES[i], def);
            int m = remapIconTint(o);
            out[i] = m;
            if (m != o) changed = true;
        }
        return changed ? new ColorStateList(COMMON_STATES, out) : csl;
    }

    private static boolean isOnBrightSaturatedSurface(View v) {
        View cur = v;
        for (int depth = 0; depth < 5 && cur != null; depth++) {
            Drawable bg = cur.getBackground();
            if (bg != null) {
                Integer orig = sDrawableOrigBg.get(bg);
                if (orig != null) {
                    if (isBrightSaturatedCta(orig)) return true;
                } else if (bg instanceof ColorDrawable) {
                    if (isBrightSaturatedCta(((ColorDrawable) bg).getColor())) return true;
                } else if (bg instanceof GradientDrawable) {
                    try {
                        ColorStateList csl = ((GradientDrawable) bg).getColor();
                        if (csl != null && isBrightSaturatedCta(csl.getDefaultColor())) return true;
                    } catch (Throwable ignored) {}
                }
            }
            try {
                ColorStateList tint = cur.getBackgroundTintList();
                if (tint != null && isBrightSaturatedCta(tint.getDefaultColor())) return true;
            } catch (Throwable ignored) {}
            ViewParent p = cur.getParent();
            cur = (p instanceof View) ? (View) p : null;
        }
        return false;
    }

    private static boolean hasGradientCorners(GradientDrawable gd) {
        try {
            if (gd.getCornerRadius() > 0.5f) return true;
            float[] radii = gd.getCornerRadii();
            if (radii != null) {
                for (float r : radii) {
                    if (r > 0.5f) return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static boolean isFullScreenBox(float w, float h) {
        return w >= (sScreenW - 8f * sDensity) && h >= (sScreenH * 0.65f);
    }

    private static boolean isCardSizedBox(float w, float h) {
        float minW = 44f * sDensity;
        float minH = 26f * sDensity;
        return w >= minW && h >= minH && !isFullScreenBox(w, h);
    }

    // -------------------------------------------------------------------------
    // Layer 1: Activity Lifecycle, Payment Safety & OLED System Bars
    // -------------------------------------------------------------------------
    private static void applyOledWindowBars(Activity act) {
        if (act == null || !active()) return;
        Window w = act.getWindow();
        if (w == null) return;
        try {
            w.setBackgroundDrawable(new ColorDrawable(OLED_BLACK));
            w.setStatusBarColor(OLED_BLACK);
            w.setNavigationBarColor(OLED_BLACK);
            WindowInsetsController wic = w.getInsetsController();
            if (wic != null) {
                int lightMask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                wic.setSystemBarsAppearance(0, lightMask);
            }
        } catch (Throwable ignored) {}
    }

    private static void hookLifecycleAndBars() {
        safeHookMethod(Application.class, "onCreate", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                syncNightMode((Application) param.thisObject);
            }
        });

        safeHookMethod(Activity.class, "onCreate", Bundle.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Activity act = (Activity) param.thisObject;
                syncNightMode(act);
                sInPaymentActivity = isPaymentActivity(act.getClass().getName());
                applyOledWindowBars(act);
            }
        });

        safeHookMethod(Activity.class, "onResume", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Activity act = (Activity) param.thisObject;
                sInPaymentActivity = isPaymentActivity(act.getClass().getName());
                applyOledWindowBars(act);
            }
        });

        Class<?> phoneWindowCls = XposedHelpers.findClassIfExists("com.android.internal.policy.PhoneWindow", null);
        if (phoneWindowCls != null) {
            XC_MethodHook barHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    int orig = (Integer) param.args[0];
                    if ((orig >>> 24) != 0) param.args[0] = OLED_BLACK;
                }
            };
            safeHookMethod(phoneWindowCls, "setStatusBarColor", int.class, barHook);
            safeHookMethod(phoneWindowCls, "setNavigationBarColor", int.class, barHook);
        }

        Class<?> insetsCls = XposedHelpers.findClassIfExists("android.view.InsetsController", null);
        if (insetsCls != null) {
            safeHookMethod(insetsCls, "setSystemBarsAppearance", int.class, int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    int appearance = (Integer) param.args[0];
                    int mask = (Integer) param.args[1];
                    int lightMask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    if ((mask & lightMask) != 0) {
                        param.args[0] = appearance & ~lightMask;
                    }
                }
            });
        }
    }

    // -------------------------------------------------------------------------
    // Layer 2: Native Surfaces, XML-Inflated Drawables & Multi-Stop Gradients
    // -------------------------------------------------------------------------
    private static int[] remapGradientStops(int[] stops, boolean isCard) {
        if (stops == null || stops.length == 0) return null;
        boolean hasRemappable = false;
        for (int c : stops) {
            if ((c >>> 24) < 25) continue;
            if (isBrightSaturatedCta(c)) return null; // preserve yellow/orange CTA button gradients
            if (isLightOrPastelSurface(c) || isDarkChromeOrBrandHeader(c)) {
                hasRemappable = true;
            } else {
                return null; // colorful promo/art gradient -> leave intact
            }
        }
        if (!hasRemappable) return null;
        int fillRgb = (isCard ? CARD_BG : OLED_BLACK) & 0x00FFFFFF;
        int[] out = new int[stops.length];
        for (int i = 0; i < stops.length; i++) {
            out[i] = (stops[i] & 0xFF000000) | fillRgb;
        }
        return out;
    }

    private static void patchGradientDrawableOnce(GradientDrawable gd) {
        if (gd == null || Boolean.TRUE.equals(sPatchedGrad.get(gd))) return;
        sPatchedGrad.put(gd, Boolean.TRUE);

        boolean isCard = hasGradientCorners(gd);
        boolean changed = false;
        sInInternalSet.set(Boolean.TRUE);
        try {
            ColorStateList csl = gd.getColor();
            if (csl != null) {
                int def = csl.getDefaultColor();
                sDrawableOrigBg.put(gd, def);
                ColorStateList mapped = remapSurfaceCsl(csl, isCard);
                if (mapped != csl) {
                    gd.setColor(mapped);
                    changed = true;
                }
            }
            int[] stops = gd.getColors();
            if (stops != null && stops.length > 0) {
                int[] mappedStops = remapGradientStops(stops, isCard);
                if (mappedStops != null) {
                    gd.setColors(mappedStops);
                    changed = true;
                }
            }
            if (changed && isCard) {
                Rect b = gd.getBounds();
                if (b.isEmpty() || isCardSizedBox(b.width(), b.height())) {
                    gd.setStroke(sDp1, sAccentBoxBorder);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            sInInternalSet.remove();
        }
    }

    private static void hookNativeSurfacesAndGradients(ClassLoader cl) {
        safeHookMethod(View.class, "setBackgroundColor", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                int orig = (Integer) param.args[0];
                int mapped = remapSurfaceColor(orig, false);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(View.class, "setBackgroundTintList", ColorStateList.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                ColorStateList orig = (ColorStateList) param.args[0];
                if (orig == null) return;
                View v = (View) param.thisObject;
                boolean isCard = (v.getBackground() instanceof GradientDrawable)
                        && hasGradientCorners((GradientDrawable) v.getBackground());
                ColorStateList mapped = remapSurfaceCsl(orig, isCard);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        // ColorDrawable: ctor + setColor + draw (catches XML-inflated white/blue ColorDrawables)
        XC_MethodHook cdSetHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                int orig = (Integer) param.args[0];
                Drawable d = (Drawable) param.thisObject;
                if (d != null) sDrawableOrigBg.put(d, orig);
                int mapped = remapSurfaceColor(orig, false);
                if (mapped != orig) param.args[0] = mapped;
            }
        };
        safeHookCtor(ColorDrawable.class, int.class, cdSetHook);
        safeHookMethod(ColorDrawable.class, "setColor", int.class, cdSetHook);
        safeHookMethod(ColorDrawable.class, "draw", Canvas.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                ColorDrawable cd = (ColorDrawable) param.thisObject;
                int orig = cd.getColor();
                int mapped = remapSurfaceColor(orig, false);
                if (mapped != orig) {
                    sDrawableOrigBg.put(cd, orig);
                    sInInternalSet.set(Boolean.TRUE);
                    try { cd.setColor(mapped); } finally { sInInternalSet.remove(); }
                }
            }
        });

        // GradientDrawable: solid + multi-stop setColors + XML-inflated draw
        safeHookMethod(GradientDrawable.class, "setColor", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                GradientDrawable gd = (GradientDrawable) param.thisObject;
                int orig = (Integer) param.args[0];
                sDrawableOrigBg.put(gd, orig);
                boolean isCard = hasGradientCorners(gd);
                int mapped = remapSurfaceColor(orig, isCard);
                if (mapped != orig) {
                    param.args[0] = mapped;
                    if (isCard) {
                        try { gd.setStroke(sDp1, sAccentBoxBorder); } catch (Throwable ignored) {}
                    }
                }
            }
        });

        safeHookMethod(GradientDrawable.class, "setColor", ColorStateList.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                GradientDrawable gd = (GradientDrawable) param.thisObject;
                ColorStateList orig = (ColorStateList) param.args[0];
                if (orig == null) return;
                sDrawableOrigBg.put(gd, orig.getDefaultColor());
                boolean isCard = hasGradientCorners(gd);
                ColorStateList mapped = remapSurfaceCsl(orig, isCard);
                if (mapped != orig) {
                    param.args[0] = mapped;
                    if (isCard) {
                        try { gd.setStroke(sDp1, sAccentBoxBorder); } catch (Throwable ignored) {}
                    }
                }
            }
        });

        XC_MethodHook gdColorsHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                int[] orig = (int[]) param.args[0];
                GradientDrawable gd = (GradientDrawable) param.thisObject;
                boolean isCard = hasGradientCorners(gd);
                int[] mapped = remapGradientStops(orig, isCard);
                if (mapped != null) {
                    param.args[0] = mapped;
                    if (isCard) {
                        try { gd.setStroke(sDp1, sAccentBoxBorder); } catch (Throwable ignored) {}
                    }
                }
            }
        };
        safeHookMethod(GradientDrawable.class, "setColors", int[].class, gdColorsHook);
        safeHookMethod(GradientDrawable.class, "setColors", int[].class, float[].class, gdColorsHook);
        safeHookMethod(GradientDrawable.class, "draw", Canvas.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                patchGradientDrawableOnce((GradientDrawable) param.thisObject);
            }
        });

        // LinearGradient ctors: catches Amazon peach/white-fade headers + Flipkart LinearGradientView
        safeHookCtor(LinearGradient.class,
                float.class, float.class, float.class, float.class,
                int[].class, float[].class, Shader.TileMode.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!active()) return;
                        int[] mapped = remapGradientStops((int[]) param.args[4], false);
                        if (mapped != null) param.args[4] = mapped;
                    }
                });

        safeHookCtor(LinearGradient.class,
                float.class, float.class, float.class, float.class,
                int.class, int.class, Shader.TileMode.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!active()) return;
                        int c0 = (Integer) param.args[4];
                        int c1 = (Integer) param.args[5];
                        int[] mapped = remapGradientStops(new int[]{c0, c1}, false);
                        if (mapped != null) {
                            param.args[4] = mapped[0];
                            param.args[5] = mapped[1];
                        }
                    }
                });

        // Canvas.drawColor / drawRGB / drawARGB catches direct white background clears
        XC_MethodHook canvasColorHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                int orig = (Integer) param.args[0];
                int mapped = remapSurfaceColor(orig, false);
                if (mapped != orig) param.args[0] = mapped;
            }
        };
        safeHookMethod(Canvas.class, "drawColor", int.class, canvasColorHook);
        safeHookMethod(Canvas.class, "drawColor", int.class, PorterDuff.Mode.class, canvasColorHook);
        safeHookMethod(Canvas.class, "drawColor", int.class, BlendMode.class, canvasColorHook);

        // AndroidX CardView
        Class<?> cardCls = XposedHelpers.findClassIfExists("androidx.cardview.widget.CardView", cl);
        if (cardCls != null) {
            safeHookIfDeclared(cardCls, "setCardBackgroundColor", new Class<?>[]{int.class}, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    int orig = (Integer) param.args[0];
                    int mapped = remapSurfaceColor(orig, true);
                    if (mapped != orig) param.args[0] = mapped;
                }
            });
            safeHookIfDeclared(cardCls, "setCardBackgroundColor", new Class<?>[]{ColorStateList.class}, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    ColorStateList orig = (ColorStateList) param.args[0];
                    ColorStateList mapped = remapSurfaceCsl(orig, true);
                    if (mapped != orig) param.args[0] = mapped;
                }
            });
        }
    }

    // -------------------------------------------------------------------------
    // Layer 3: Obfuscation-Proof RN 0.76+ Fabric, Legacy RN & MaterialShapeDrawable
    // -------------------------------------------------------------------------
    private static void wrapSurfaceDraw(Class<?> cls, String methodName) {
        if (cls == null) return;
        safeHookIfDeclared(cls, methodName, new Class<?>[]{Canvas.class}, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (active()) pushSurfaceDraw();
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (inSurfaceDraw()) popSurfaceDraw();
            }
        });
    }

    private static void hookRnColorSetters(Class<?> cls) {
        if (cls == null) return;
        XC_MethodHook setterHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                if (param.args == null || param.args.length < 1 || !(param.args[0] instanceof Integer)) return;
                Drawable d = (Drawable) param.thisObject;
                int orig = (Integer) param.args[0];
                sDrawableOrigBg.put(d, orig);
                boolean isCard = Boolean.TRUE.equals(sDrawableRoundedCard.get(d));
                int mapped = remapSurfaceColor(orig, isCard);
                if (mapped != orig) {
                    param.args[0] = mapped;
                    if (sLoggedRn.compareAndSet(false, true)) {
                        XposedBridge.log(TAG + "RN drawable active (" + cls.getSimpleName()
                                + " " + hexRgb(orig) + " -> " + hexRgb(mapped) + ")");
                    }
                }
            }
        };
        safeHookAllIfPresent(cls, "setColor", setterHook);
        safeHookAllIfPresent(cls, "setBackgroundColor", setterHook);
    }

    private static void hookReactNativeAndObfuscatedDrawables(ClassLoader cl) {
        // React Native 0.76+ (Flipkart) + Legacy RN (Amazon) + MaterialShapeDrawable + ShapeDrawable + LinearGradientView
        String[] surfaceDrawables = new String[]{
                "com.facebook.react.uimanager.drawable.BackgroundDrawable",
                "com.facebook.react.uimanager.drawable.CSSBackgroundDrawable",
                "com.facebook.react.uimanager.drawable.CompositeBackgroundDrawable",
                "com.facebook.react.views.view.ReactViewBackgroundDrawable",
                "com.google.android.material.shape.MaterialShapeDrawable"
        };
        for (String name : surfaceDrawables) {
            Class<?> c = XposedHelpers.findClassIfExists(name, cl);
            if (c != null) {
                hookRnColorSetters(c);
                wrapSurfaceDraw(c, "draw");
            }
        }
        wrapSurfaceDraw(ShapeDrawable.class, "draw");

        Class<?> fkGradView = XposedHelpers.findClassIfExists(
                "com.flipkart.reactuimodules.reusableviews.lineargradient.LinearGradientView", cl);
        if (fkGradView != null) {
            wrapSurfaceDraw(fkGradView, "onDraw");
        }

        // Scoped Canvas fill/border interceptor — ONLY active inside surface drawable draws (zero overhead elsewhere)
        safeHookMethod(Canvas.class, "drawRect",
                float.class, float.class, float.class, float.class, Paint.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!inSurfaceDraw() || !active()) return;
                        Paint p = (Paint) param.args[4];
                        if (p == null || p == sBorderPaint || p.getShader() != null) return;
                        int orig = p.getColor();
                        if (p.getStyle() == Paint.Style.STROKE) {
                            if (luma(orig) >= 165 && satDelta(orig) <= 36) {
                                param.setObjectExtra("orig", orig);
                                p.setColor((orig & 0xFF000000) | (sAccentBoxBorder & 0x00FFFFFF));
                            }
                            return;
                        }
                        int mapped = remapSurfaceColor(orig, false);
                        if (mapped != orig) {
                            param.setObjectExtra("orig", orig);
                            p.setColor(mapped);
                            if (sLoggedRn.compareAndSet(false, true)) {
                                XposedBridge.log(TAG + "surface drawRect remap (" + hexRgb(orig) + " -> " + hexRgb(mapped) + ")");
                            }
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object o = param.getObjectExtra("orig");
                        if (o instanceof Integer) {
                            ((Paint) param.args[4]).setColor((Integer) o);
                        }
                    }
                });

        safeHookMethod(Canvas.class, "drawRoundRect",
                float.class, float.class, float.class, float.class, float.class, float.class, Paint.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!inSurfaceDraw() || !active()) return;
                        Paint p = (Paint) param.args[6];
                        if (p == null || p == sBorderPaint || p.getShader() != null) return;
                        float l = (Float) param.args[0], t = (Float) param.args[1];
                        float r = (Float) param.args[2], b = (Float) param.args[3];
                        boolean card = isCardSizedBox(r - l, b - t);
                        int orig = p.getColor();
                        if (p.getStyle() == Paint.Style.STROKE) {
                            if (luma(orig) >= 165 && satDelta(orig) <= 36) {
                                param.setObjectExtra("orig", orig);
                                p.setColor((orig & 0xFF000000) | (sAccentBoxBorder & 0x00FFFFFF));
                            }
                            return;
                        }
                        int mapped = remapSurfaceColor(orig, card);
                        if (mapped != orig) {
                            param.setObjectExtra("orig", orig);
                            param.setObjectExtra("drawBorder", card);
                            p.setColor(mapped);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object o = param.getObjectExtra("orig");
                        if (o instanceof Integer) {
                            ((Paint) param.args[6]).setColor((Integer) o);
                            if (Boolean.TRUE.equals(param.getObjectExtra("drawBorder"))) {
                                Canvas c = (Canvas) param.thisObject;
                                c.drawRoundRect(
                                        (Float) param.args[0], (Float) param.args[1],
                                        (Float) param.args[2], (Float) param.args[3],
                                        (Float) param.args[4], (Float) param.args[5],
                                        sBorderPaint);
                            }
                        }
                    }
                });

        safeHookMethod(Canvas.class, "drawPath", Path.class, Paint.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!inSurfaceDraw() || !active()) return;
                Path path = (Path) param.args[0];
                Paint p = (Paint) param.args[1];
                if (path == null || p == null || p == sBorderPaint || p.getShader() != null) return;
                int orig = p.getColor();
                if (p.getStyle() == Paint.Style.STROKE) {
                    if (luma(orig) >= 165 && satDelta(orig) <= 36) {
                        param.setObjectExtra("orig", orig);
                        p.setColor((orig & 0xFF000000) | (sAccentBoxBorder & 0x00FFFFFF));
                    }
                    return;
                }
                path.computeBounds(sPathBounds, true);
                boolean card = isCardSizedBox(sPathBounds.width(), sPathBounds.height());
                int mapped = remapSurfaceColor(orig, card);
                if (mapped != orig) {
                    param.setObjectExtra("orig", orig);
                    param.setObjectExtra("drawBorder", card);
                    p.setColor(mapped);
                    if (sLoggedRn.compareAndSet(false, true)) {
                        XposedBridge.log(TAG + "surface drawPath remap (" + hexRgb(orig) + " -> " + hexRgb(mapped) + " card=" + card + ")");
                    }
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Object o = param.getObjectExtra("orig");
                if (o instanceof Integer) {
                    ((Paint) param.args[1]).setColor((Integer) o);
                    if (Boolean.TRUE.equals(param.getObjectExtra("drawBorder"))) {
                        ((Canvas) param.thisObject).drawPath((Path) param.args[0], sBorderPaint);
                    }
                }
            }
        });
    }

    // -------------------------------------------------------------------------
    // Layer 4: Contrast-Safe Readable Text + Auto-Lifted Dark Monochrome Icons
    // -------------------------------------------------------------------------
    private static int classifySmallDarkIcon(Drawable d, int drawW, int drawH) {
        if (d == null) return ICON_KEEP;
        if (Looper.myLooper() != Looper.getMainLooper()) return ICON_KEEP;

        // Strictly target small UI icons (bottom tabs, search lens/mic/camera, section arrows <= 44dp)
        // Product photos are much larger and skipped in O(1)
        int maxPx = Math.round(44f * sDensity);
        int minPx = Math.round(6f * sDensity);
        int w = (drawW > 0) ? drawW : d.getIntrinsicWidth();
        int h = (drawH > 0) ? drawH : d.getIntrinsicHeight();
        if (w < minPx || h < minPx || w > maxPx || h > maxPx) return ICON_KEEP;

        Drawable cur = d.getCurrent();
        if (cur == null) return ICON_KEEP;

        Integer cached = sIconClassCache.get(cur);
        if (cached != null) return cached;

        int result = ICON_KEEP;
        sInIconSample.set(Boolean.TRUE);
        try {
            int opaque = 0;
            int darkNeutral = 0;

            if (cur instanceof BitmapDrawable) {
                Bitmap bm = ((BitmapDrawable) cur).getBitmap();
                if (bm == null || bm.isRecycled() || bm.getConfig() == Bitmap.Config.HARDWARE) {
                    sIconClassCache.put(cur, ICON_KEEP);
                    return ICON_KEEP;
                }
                int bw = bm.getWidth();
                int bh = bm.getHeight();
                if (bw > 0 && bh > 0 && bw <= maxPx * 2 && bh <= maxPx * 2) {
                    int stepX = Math.max(1, bw / 10);
                    int stepY = Math.max(1, bh / 10);
                    for (int y = 0; y < bh; y += stepY) {
                        for (int x = 0; x < bw; x += stepX) {
                            int px = bm.getPixel(x, y);
                            if ((px >>> 24) < 60) continue;
                            opaque++;
                            if (luma(px) <= 95 && satDelta(px) <= 36) darkNeutral++;
                        }
                    }
                }
            } else {
                if (sSampleBitmap == null) {
                    sSampleBitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
                    sSampleCanvas = new Canvas(sSampleBitmap);
                }
                Rect savedBounds = new Rect(cur.getBounds());
                sSampleBitmap.eraseColor(0);
                cur.setBounds(0, 0, 16, 16);
                cur.draw(sSampleCanvas);
                cur.setBounds(savedBounds);

                sSampleBitmap.getPixels(sSamplePixels, 0, 16, 0, 0, 16, 16);
                for (int px : sSamplePixels) {
                    if ((px >>> 24) < 60) continue;
                    opaque++;
                    if (luma(px) <= 95 && satDelta(px) <= 36) darkNeutral++;
                }
            }

            if (opaque >= 3 && (darkNeutral * 100 >= opaque * 80)) {
                result = ICON_DARK_MONO;
            }
        } catch (Throwable ignored) {
            result = ICON_KEEP;
        } finally {
            sInIconSample.remove();
        }

        sIconClassCache.put(cur, result);
        return result;
    }

    private static void liftIconDrawableIfDark(Drawable d, int drawW, int drawH, View host) {
        if (d == null || isOnBrightSaturatedSurface(host)) return;
        Drawable cur = d.getCurrent();
        if (cur == null || cur.getColorFilter() == sLightIconFilter) return;
        if (cur.getColorFilter() != null) return; // already tinted by app/hook
        if (classifySmallDarkIcon(d, drawW, drawH) == ICON_DARK_MONO) {
            cur.setColorFilter(sLightIconFilter);
            if (sLoggedIcon.compareAndSet(false, true)) {
                XposedBridge.log(TAG + "dark monochrome icon lifted (" + cur.getClass().getSimpleName() + ")");
            }
        }
    }

    private static void hookReadableTextAndDarkIcons() {
        safeHookMethod(TextView.class, "setTextColor", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                TextView tv = (TextView) param.thisObject;
                boolean bright = isOnBrightSaturatedSurface(tv);
                int orig = (Integer) param.args[0];
                int mapped = remapTextColor(orig, bright);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(TextView.class, "setTextColor", ColorStateList.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                TextView tv = (TextView) param.thisObject;
                boolean bright = isOnBrightSaturatedSurface(tv);
                ColorStateList orig = (ColorStateList) param.args[0];
                ColorStateList mapped = remapTextCsl(orig, bright);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(TextView.class, "setHintTextColor", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                int orig = (Integer) param.args[0];
                int mapped = remapTextColor(orig, false);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(TextView.class, "setHintTextColor", ColorStateList.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                ColorStateList orig = (ColorStateList) param.args[0];
                ColorStateList mapped = remapTextCsl(orig, false);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(TextView.class, "onDraw", Canvas.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                TextView tv = (TextView) param.thisObject;
                boolean bright = isOnBrightSaturatedSurface(tv);
                sInBrightSurface.set(bright);
                TextPaint tp = tv.getPaint();
                if (tp != null) {
                    int c = tp.getColor();
                    int m = remapTextColor(c, bright);
                    if (m != c) tp.setColor(m);
                }
                if (!bright) {
                    Drawable[] cd = tv.getCompoundDrawablesRelative();
                    if (cd != null) {
                        for (Drawable d : cd) {
                            if (d != null) {
                                Rect b = d.getBounds();
                                liftIconDrawableIfDark(d, b.width(), b.height(), tv);
                            }
                        }
                    }
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                sInBrightSurface.remove();
            }
        });

        safeHookMethod(ForegroundColorSpan.class, "updateDrawState", TextPaint.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!active()) return;
                TextPaint ds = (TextPaint) param.args[0];
                if (ds == null) return;
                boolean bright = Boolean.TRUE.equals(sInBrightSurface.get());
                int c = ds.getColor();
                int m = remapTextColor(c, bright);
                if (m != c) ds.setColor(m);
            }
        });

        // Lift baked-dark VectorDrawable/small monochrome ImageView icons (bottom bar, search lens/mic/camera, arrows)
        safeHookMethod(ImageView.class, "onDraw", Canvas.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                ImageView iv = (ImageView) param.thisObject;
                if (iv.getColorFilter() != null) return;
                Drawable d = iv.getDrawable();
                if (d == null) return;
                int w = iv.getWidth() - iv.getPaddingLeft() - iv.getPaddingRight();
                int h = iv.getHeight() - iv.getPaddingTop() - iv.getPaddingBottom();
                liftIconDrawableIfDark(d, w, h, iv);
            }
        });

        XC_MethodHook iconTintHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                int orig = (Integer) param.args[0];
                int mapped = remapIconTint(orig);
                if (mapped != orig) param.args[0] = mapped;
            }
        };
        safeHookMethod(Drawable.class, "setTint", int.class, iconTintHook);
        safeHookMethod(Drawable.class, "setTintList", ColorStateList.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                ColorStateList orig = (ColorStateList) param.args[0];
                ColorStateList mapped = remapIconCsl(orig);
                if (mapped != orig) param.args[0] = mapped;
            }
        });
        safeHookCtor(PorterDuffColorFilter.class, int.class, PorterDuff.Mode.class, iconTintHook);
        safeHookCtor(BlendModeColorFilter.class, int.class, BlendMode.class, iconTintHook);
    }

    // -------------------------------------------------------------------------
    // Layer 5: Amazon & Flipkart WebView Engine (Intact Deal Tiles + Fixed Observer)
    // -------------------------------------------------------------------------
    private static void hookWebViewClientHierarchy(Class<?> startCls) {
        if (startCls == null || sClientInjectHook == null) return;
        for (Class<?> c = startCls; c != null && c != Object.class; c = c.getSuperclass()) {
            if (!WebViewClient.class.isAssignableFrom(c)) break;
            if (!sHookedWebClients.add(c)) continue;
            safeHookIfDeclared(c, "onPageStarted", new Class<?>[]{WebView.class, String.class, Bitmap.class}, sClientInjectHook);
            safeHookIfDeclared(c, "onPageCommitVisible", new Class<?>[]{WebView.class, String.class}, sClientInjectHook);
            safeHookIfDeclared(c, "onPageFinished", new Class<?>[]{WebView.class, String.class}, sClientInjectHook);
        }
    }

    private static void hookWebChromeClientHierarchy(Class<?> startCls) {
        if (startCls == null || sChromeProgressHook == null) return;
        for (Class<?> c = startCls; c != null && c != Object.class; c = c.getSuperclass()) {
            if (!WebChromeClient.class.isAssignableFrom(c)) break;
            if (!sHookedChromeClients.add(c)) continue;
            safeHookIfDeclared(c, "onProgressChanged", new Class<?>[]{WebView.class, int.class}, sChromeProgressHook);
        }
    }

    private static void attachLiveClients(WebView wv) {
        if (wv == null) return;
        try {
            WebViewClient wvc = wv.getWebViewClient();
            if (wvc != null) hookWebViewClientHierarchy(wvc.getClass());
        } catch (Throwable ignored) {}
        try {
            WebChromeClient wcc = wv.getWebChromeClient();
            if (wcc != null) hookWebChromeClientHierarchy(wcc.getClass());
        } catch (Throwable ignored) {}
    }

    private static boolean shouldThrottle(WebView wv, long minGapMs) {
        long now = SystemClock.uptimeMillis();
        synchronized (sLastInjectMs) {
            Long prev = sLastInjectMs.get(wv);
            if (prev != null && (now - prev) < minGapMs) return true;
            sLastInjectMs.put(wv, now);
            return false;
        }
    }

    private static void darkenWebViewBacking(WebView wv) {
        if (wv == null) return;
        try { wv.setBackgroundColor(OLED_BLACK); } catch (Throwable ignored) {}
        try {
            ViewParent p = wv.getParent();
            if (p instanceof View) ((View) p).setBackgroundColor(OLED_BLACK);
        } catch (Throwable ignored) {}
    }

    private static boolean isPaymentOrAuthUrl(String url) {
        if (url == null || url.isEmpty()) return false;
        String u = url.toLowerCase();
        return u.contains("juspay")
                || u.contains("payu")
                || u.contains("razorpay")
                || u.contains("billdesk")
                || u.contains("npci")
                || u.contains("upi")
                || u.contains("3ds")
                || u.contains("/acs")
                || u.contains("amazonpay")
                || u.contains("/pay/")
                || u.contains("/payments")
                || u.contains("/checkout/spc")
                || u.contains("/ap/mfa")
                || u.contains("/ap/cvf");
    }

    private static boolean isShopHost(String url) {
        if (url == null || url.isEmpty() || url.startsWith("about:") || url.startsWith("data:") || url.startsWith("file:")) {
            return true;
        }
        String u = url.toLowerCase();
        int s = u.indexOf("://");
        if (s < 0) return true;
        int start = s + 3;
        int end = u.indexOf('/', start);
        String host = (end < 0) ? u.substring(start) : u.substring(start, end);
        return host.contains("amazon.") || host.contains("flipkart.");
    }

    private static void evalJs(WebView wv, String js) {
        ValueCallback<String> cb = res -> {
            if (res != null && !res.contains("els=0") && !res.contains("wait:") && sLoggedJs.compareAndSet(false, true)) {
                XposedBridge.log(TAG + "WebView JS -> " + res);
            }
        };
        if (sWebViewEvalJsMethod != null) {
            try {
                XposedBridge.invokeOriginalMethod(sWebViewEvalJsMethod, wv, new Object[]{js, cb});
                return;
            } catch (Throwable t1) {
                if (sLoggedErr.compareAndSet(false, true)) {
                    XposedBridge.log(TAG + "ERR evalJs: " + t1.getClass().getSimpleName());
                }
            }
        }
        sInOurEvalJs.set(Boolean.TRUE);
        try {
            wv.evaluateJavascript(js, cb);
        } catch (Throwable ignored) {
        } finally {
            sInOurEvalJs.remove();
        }
    }

    private static void injectShopWeb(WebView wv, String hintUrl, String via, long minGapMs) {
        if (wv == null || !active()) return;
        try {
            String url = (hintUrl != null && !hintUrl.isEmpty()) ? hintUrl : wv.getUrl();
            if (sLoggedWebView.compareAndSet(false, true)) {
                XposedBridge.log(TAG + "WebView seen (" + wv.getClass().getSimpleName() + ") via=" + via);
            }
            if (isPaymentOrAuthUrl(url)) return;
            if (!isShopHost(url)) return;
            if (minGapMs > 0 && shouldThrottle(wv, minGapMs)) return;

            attachLiveClients(wv);
            darkenWebViewBacking(wv);
            evalJs(wv, buildShopOledJs());
        } catch (Throwable ignored) {}
    }

    private static void scheduleInject(WebView wv, String hintUrl, String via) {
        if (wv == null || !active()) return;
        if (hintUrl != null && !hintUrl.isEmpty() && (isPaymentOrAuthUrl(hintUrl) || !isShopHost(hintUrl))) return;
        try {
            darkenWebViewBacking(wv);
            wv.post(() -> injectShopWeb(wv, hintUrl, via, 0L));
            wv.postDelayed(() -> injectShopWeb(wv, hintUrl, via + "+400", 0L), 400L);
            wv.postDelayed(() -> injectShopWeb(wv, hintUrl, via + "+1300", 0L), 1300L);
        } catch (Throwable ignored) {}
    }

    private static void scanTreeForWebViews(View root, String via) {
        if (root == null) return;
        if (root instanceof WebView) {
            scheduleInject((WebView) root, null, via);
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                scanTreeForWebViews(vg.getChildAt(i), via);
            }
        }
    }

    private static void hookShopWebViews() {
        sClientInjectHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.args != null && p.args.length >= 2 && p.args[0] instanceof WebView) {
                    WebView wv = (WebView) p.args[0];
                    String url = (p.args[1] instanceof String) ? (String) p.args[1] : null;
                    injectShopWeb(wv, url, "client", 0L);
                    scheduleInject(wv, url, "client_post");
                }
            }
        };

        sChromeProgressHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.args != null && p.args.length >= 2 && p.args[0] instanceof WebView) {
                    if ((Integer) p.args[1] >= 45) {
                        injectShopWeb((WebView) p.args[0], null, "progress", 400L);
                    }
                }
            }
        };

        hookWebViewClientHierarchy(WebViewClient.class);
        hookWebChromeClientHierarchy(WebChromeClient.class);

        safeHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.thisObject instanceof WebView) {
                    scheduleInject((WebView) param.thisObject, null, "attach");
                }
            }
        });

        safeHookMethod(Activity.class, "onWindowFocusChanged", boolean.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!active() || !Boolean.TRUE.equals(param.args[0])) return;
                Activity act = (Activity) param.thisObject;
                if (act != null && act.getWindow() != null) {
                    applyOledWindowBars(act);
                    scanTreeForWebViews(act.getWindow().getDecorView(), "focus");
                }
            }
        });

        safeHookMethod(WebView.class, "setWebViewClient", WebViewClient.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                WebViewClient c = (WebViewClient) param.args[0];
                if (c != null) hookWebViewClientHierarchy(c.getClass());
            }
        });

        safeHookMethod(WebView.class, "setWebChromeClient", WebChromeClient.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                WebChromeClient c = (WebChromeClient) param.args[0];
                if (c != null) hookWebChromeClientHierarchy(c.getClass());
            }
        });

        XC_MethodHook loadHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!(param.thisObject instanceof WebView)) return;
                String url = (param.args != null && param.args.length > 0 && param.args[0] instanceof String)
                        ? (String) param.args[0] : null;
                if (url != null && url.startsWith("javascript:")) return;
                scheduleInject((WebView) param.thisObject, url, "load");
            }
        };

        safeHookAllIfPresent(WebView.class, "loadUrl", loadHook);
        safeHookAllIfPresent(WebView.class, "loadData", loadHook);
        safeHookAllIfPresent(WebView.class, "loadDataWithBaseURL", loadHook);
        safeHookAllIfPresent(WebView.class, "reload", loadHook);

        try {
            sWebViewEvalJsMethod = WebView.class.getDeclaredMethod("evaluateJavascript", String.class, ValueCallback.class);
            XposedBridge.hookMethod(sWebViewEvalJsMethod, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Boolean.TRUE.equals(sInOurEvalJs.get())) return;
                    if (param.thisObject instanceof WebView) {
                        injectShopWeb((WebView) param.thisObject, null, "evaljs", 1200L);
                    }
                }
            });
            sHooksOk.incrementAndGet();
        } catch (Throwable ignored) {
            sHooksFail.incrementAndGet();
        }
    }

    private static String hexRgb(int color) {
        return String.format("#%06X", color & 0x00FFFFFF);
    }

    private static String buildShopOledJs() {
        String accBorder = hexRgb(sAccentBoxBorder);

        return "(function(){try{"
                + "var rootEl=document.documentElement||document.body;"
                + "if(!rootEl)return 'wait:noroot';"
                + "var css='"
                + "html,body,#a-page,#pageContent,#dp,#ppd,#search,.s-main-slot,.a-container,#nav-main,#navbar-main,#nav-subnav,"
                + "#gw-mobile-detail-page,header,nav,footer,[role=\"main\"],[role=\"banner\"],[role=\"navigation\"]{"
                + "background:#000!important;background-color:#000!important;color:#ededed;}"
                // Fix blacked-out Amazon Deals tiles: kill mix-blend-mode:multiply and grey image overlays
                + "img,picture,video,canvas,.s-image,.a-dynamic-image,._deals-shoveler-v2_style_dealImage__3nlqg,"
                + "[data-soled-card] *{"
                + "mix-blend-mode:normal!important;background-blend-mode:normal!important;}"
                + "img,picture,video,canvas,.s-image,.a-dynamic-image{"
                + "filter:none!important;-webkit-filter:none!important;opacity:1!important;}"
                + ".s-product-image-container,.a-section.aok-relative img,.a-dynamic-image{border-radius:10px!important;}"
                + ".a-section::after,.a-link-normal::after{background-color:transparent!important;}"
                // Single accented rounded card per product/section
                + "[data-soled-card=\"1\"]{"
                + "background:#0b0b0b!important;background-color:#0b0b0b!important;"
                + "border:1px solid " + accBorder + "!important;border-radius:14px!important;"
                + "box-shadow:none!important;overflow:hidden!important;}"
                // Inputs
                + "input,textarea,select{"
                + "background:#141414!important;background-color:#141414!important;color:#f5f5f5!important;"
                + "border:1px solid " + accBorder + "!important;border-radius:10px!important;}"
                + "input::placeholder,textarea::placeholder{color:#9a9a9a!important;}"
                // Bright yellow/orange CTA text protection
                + "[data-soled-bright=\"1\"],[data-soled-bright=\"1\"] *{color:#0f1111!important;}"
                + "hr,.a-divider-inner{border-color:#262626!important;background:none!important;}"
                + "';"
                + "var mode='none';"
                + "try{if(document.adoptedStyleSheets!==undefined){"
                + "var sh=window.__sOledSheet;if(!sh){sh=new CSSStyleSheet();window.__sOledSheet=sh;}"
                + "sh.replaceSync(css);"
                + "var arr=Array.prototype.slice.call(document.adoptedStyleSheets);"
                + "if(arr.indexOf(sh)<0){arr.push(sh);document.adoptedStyleSheets=arr;}"
                + "mode='adopted';"
                + "}}catch(e){}"
                + "try{var st=document.getElementById('shop-oled-mono');"
                + "if(!st){st=document.createElement('style');st.id='shop-oled-mono';}"
                + "st.textContent=css;(document.head||rootEl).appendChild(st);"
                + "if(mode==='none')mode='style';"
                + "}catch(e){}"
                + "if(!window.__sOledRun){"
                + "var q=new Set(),raf=0;"
                + "var SKIP={IMG:1,PICTURE:1,VIDEO:1,CANVAS:1,SCRIPT:1,STYLE:1,SOURCE:1};"
                + "function pRgb(s){var m=/rgba?\\((\\d+),\\s*(\\d+),\\s*(\\d+)(?:,\\s*([\\d.]+))?\\)/.exec(s);"
                + "return m?[+m[1],+m[2],+m[3],m[4]===undefined?1:+m[4]]:null;}"
                + "function luma(c){return (299*c[0]+587*c[1]+114*c[2])/1000;}"
                + "function sat(c){return Math.max(c[0],c[1],c[2])-Math.min(c[0],c[1],c[2]);}"
                + "function isBrightCta(c){return c[3]>0.7&&luma(c)>=160&&sat(c)>=145&&c[0]>200&&c[1]>=120&&c[2]<110;}"
                + "function liftColor(c){var y=luma(c),d=sat(c);"
                + "if(y>=142)return null;"
                + "if(d<=30)return y<=64?'#f2f2f2':'#b8b8b8';"
                + "var boost=y<20?3.2:Math.min(3.2,172/y);"
                + "var r=Math.min(255,Math.round(c[0]*boost+40));"
                + "var g=Math.min(255,Math.round(c[1]*boost+40));"
                + "var b=Math.min(255,Math.round(c[2]*boost+40));"
                + "return 'rgb('+r+','+g+','+b+')';}"
                + "function tagCards(){"
                + "var sel='.s-result-item[data-asin]:not([data-asin=\"\"]),.a-cardui,.a-box,.puis-card-container,"
                + ".s-card-container,#buybox,#corePriceDisplay_desktop_feature_div,.a-carousel-card,[data-id],._2kHMtA,._1xHGtK';"
                + "var cand=document.querySelectorAll(sel),toTag=[];"
                + "for(var i=0;i<cand.length;i++){var el=cand[i];"
                + "if(!el||!el.isConnected||el.hasAttribute('data-soled-card'))continue;"
                + "if(el.closest('[data-soled-card],header,nav,footer,#nav-main'))continue;"
                + "if(el.querySelector('[data-soled-card]'))continue;"
                + "var h=el.offsetHeight,w=el.offsetWidth;"
                + "if(h<44||w<110||h>window.innerHeight*2.4)continue;"
                + "var nested=false;"
                + "for(var j=0;j<toTag.length;j++){if(toTag[j].contains(el)||el.contains(toTag[j])){nested=true;break;}}"
                + "if(!nested)toTag.push(el);}"
                + "for(var k=0;k<toTag.length;k++){toTag[k].setAttribute('data-soled-card','1');}"
                + "}"
                + "function flush(){raf=0;tagCards();var nodes=Array.from(q);q.clear();"
                + "var bgW=[],biW=[],fgW=[],bdW=[],brW=[],svgW=[];"
                + "for(var i=0;i<nodes.length;i++){var el=nodes[i];if(!el||!el.isConnected||SKIP[el.tagName])continue;"
                + "var cs=getComputedStyle(el);"
                + "if(el.tagName==='SVG'||el.tagName==='svg'||el.tagName==='PATH'||el.tagName==='path'){"
                + "var rct=el.getBoundingClientRect();"
                + "if(rct.width>4&&rct.width<=40&&rct.height>4&&rct.height<=40){"
                + "var fl=pRgb(cs.fill);if(fl&&fl[3]>0.2&&luma(fl)<=95&&sat(fl)<=36)svgW.push([el,'fill','#e6e6e6']);"
                + "var sk=pRgb(cs.stroke);if(sk&&sk[3]>0.2&&luma(sk)<=95&&sat(sk)<=36)svgW.push([el,'stroke','#e6e6e6']);}"
                + "continue;}"
                + "var inCard=!!el.closest('[data-soled-card]');"
                + "var isCard=el.hasAttribute('data-soled-card');"
                + "var bg=pRgb(cs.backgroundColor);"
                + "if(bg&&bg[3]>0.18){var y=luma(bg),d=sat(bg);"
                + "if(isBrightCta(bg)){brW.push(el);}"
                + "else if(!isCard){"
                + "if((y>=170&&d<=36)||(y>=165&&d<=130)){"
                + "var hasImg=el.querySelector(':scope>img,:scope>picture');"
                + "bgW.push([el,hasImg?'#121212':(inCard?'transparent':'#000')]);}"
                + "else if(y>4&&y<=78&&d<=46&&bg[2]>=bg[1]&&bg[1]>=bg[0]){bgW.push([el,inCard?'transparent':'#000']);}}}"
                + "var bi=cs.backgroundImage;"
                + "if(bi&&bi.indexOf('linear-gradient')>=0&&bi.indexOf('url(')<0&&!el.hasAttribute('data-soled-bright')){"
                + "if(/rgba?\\(\\s*(?:1[6-9][0-9]|2[0-5][0-9])/.test(bi)){biW.push([el,'none']);}}"
                + "if(!el.closest('[data-soled-bright]')){"
                + "var fg=pRgb(cs.color);"
                + "if(fg&&fg[3]>0.2){var lf=liftColor(fg);if(lf)fgW.push([el,lf]);}}"
                + "if(!isCard){"
                + "var bw=parseFloat(cs.borderTopWidth)+parseFloat(cs.borderBottomWidth)+parseFloat(cs.borderLeftWidth)+parseFloat(cs.borderRightWidth);"
                + "if(bw>0){var bc=pRgb(cs.borderTopColor)||pRgb(cs.borderBottomColor);"
                + "if(bc&&bc[3]>0.2&&luma(bc)>=165&&sat(bc)<=36){bdW.push([el,'" + accBorder + "']);}}}}"
                + "for(var a=0;a<brW.length;a++){brW[a].setAttribute('data-soled-bright','1');}"
                + "for(var b=0;b<bgW.length;b++){bgW[b][0].style.setProperty('background-color',bgW[b][1],'important');}"
                + "for(var c=0;c<biW.length;c++){biW[c][0].style.setProperty('background-image',biW[c][1],'important');}"
                + "for(var d=0;d<fgW.length;d++){fgW[d][0].style.setProperty('color',fgW[d][1],'important');}"
                + "for(var e=0;e<bdW.length;e++){bdW[e][0].style.setProperty('border-color',bdW[e][1],'important');}"
                + "for(var s=0;s<svgW.length;s++){svgW[s][0].style.setProperty(svgW[s][1],svgW[s][2],'important');}}"
                + "window.__sOledRun=function(root){if(!root||root.nodeType!==1)return;q.add(root);"
                + "var ch=root.querySelectorAll('div,section,article,header,nav,footer,main,aside,a,span,p,h1,h2,h3,h4,li,td,th,button,label,strong,b,svg,path');"
                + "for(var i=0;i<ch.length&&i<750;i++){var c=ch[i];q.add(c);if(c.shadowRoot)window.__sOledRun(c.shadowRoot);}"
                + "if(!raf)raf=requestAnimationFrame(flush);};"
                + "new MutationObserver(function(ms){for(var i=0;i<ms.length;i++){var ad=ms[i].addedNodes;"
                + "for(var j=0;j<ad.length;j++)if(ad[j].nodeType===1)window.__sOledRun(ad[j]);}})"
                + ".observe(rootEl,{childList:true,subtree:true});"
                + "}"
                + "window.__sOledRun(document.body||rootEl);"
                + "return 'ok:'+mode+':els='+(document.body?document.body.getElementsByTagName('*').length:0)+':cards='+document.querySelectorAll('[data-soled-card]').length;"
                + "}catch(e){return 'err:'+e;}})();";
    }
}

