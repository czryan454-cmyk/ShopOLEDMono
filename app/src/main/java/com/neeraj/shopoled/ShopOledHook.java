package com.neeraj.shopoled;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.BlendModeColorFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.view.TextureView;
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

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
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
    private static final String PKG_ZOMATO   = "com.application.zomato";
    private static final String PKG_DISTRICT = "com.application.zomato.district";
    private static final String PKG_RAPIDO   = "com.rapido.passenger";

    private static final int OLED_BLACK     = 0xFF000000;
    private static final int CARD_BG        = 0xFF0C0C0C;
    private static final int CARD_BG_DARK   = 0xFF0E0E0E;
    private static final int INPUT_BG       = 0xFF141414;
    private static final int CTA_DARK_BG    = 0xFF242424;
    private static final int CTA_BORDER     = 0xFF787878;
    private static final int TEXT_PRIMARY   = 0xFFF2F2F2;
    private static final int TEXT_SECONDARY = 0xFFB8B8B8;
    private static final int ICON_LIGHT     = 0xFFE6E6E6;

    private static final int ICON_KEEP      = 1;
    private static final int ICON_DARK_MONO = 2;

    private static final int RES_KEEP  = 1;
    private static final int RES_REMAP = 2;

    private static final int[][] COMMON_STATES = new int[][]{
            new int[]{-android.R.attr.state_enabled},
            new int[]{android.R.attr.state_checked},
            new int[]{android.R.attr.state_selected},
            new int[]{android.R.attr.state_activated},
            new int[]{android.R.attr.state_pressed},
            new int[]{android.R.attr.state_focused},
            new int[]{}
    };

    private static final String OLED_MONO_MAP_JSON =
            "["
            + "{\"elementType\":\"geometry\",\"stylers\":[{\"color\":\"#000000\"}]},"
            + "{\"elementType\":\"labels.icon\",\"stylers\":[{\"visibility\":\"off\"}]},"
            + "{\"elementType\":\"labels.text.fill\",\"stylers\":[{\"color\":\"#9e9e9e\"}]},"
            + "{\"elementType\":\"labels.text.stroke\",\"stylers\":[{\"color\":\"#000000\"}]},"
            + "{\"featureType\":\"administrative\",\"elementType\":\"geometry\",\"stylers\":[{\"color\":\"#262626\"}]},"
            + "{\"featureType\":\"landscape\",\"elementType\":\"geometry\",\"stylers\":[{\"color\":\"#050505\"}]},"
            + "{\"featureType\":\"poi\",\"elementType\":\"geometry\",\"stylers\":[{\"color\":\"#0d0d0d\"}]},"
            + "{\"featureType\":\"poi.park\",\"elementType\":\"geometry\",\"stylers\":[{\"color\":\"#0a0a0a\"}]},"
            + "{\"featureType\":\"road\",\"elementType\":\"geometry.fill\",\"stylers\":[{\"color\":\"#1f1f1f\"}]},"
            + "{\"featureType\":\"road\",\"elementType\":\"geometry.stroke\",\"stylers\":[{\"color\":\"#000000\"}]},"
            + "{\"featureType\":\"road.arterial\",\"elementType\":\"geometry.fill\",\"stylers\":[{\"color\":\"#2c2c2c\"}]},"
            + "{\"featureType\":\"road.highway\",\"elementType\":\"geometry.fill\",\"stylers\":[{\"color\":\"#3d3d3d\"}]},"
            + "{\"featureType\":\"road.highway\",\"elementType\":\"geometry.stroke\",\"stylers\":[{\"color\":\"#141414\"}]},"
            + "{\"featureType\":\"transit\",\"elementType\":\"geometry\",\"stylers\":[{\"color\":\"#141414\"}]},"
            + "{\"featureType\":\"water\",\"elementType\":\"geometry\",\"stylers\":[{\"color\":\"#090909\"}]},"
            + "{\"featureType\":\"water\",\"elementType\":\"labels.text.fill\",\"stylers\":[{\"color\":\"#5a5a5a\"}]}"
            + "]";

    private static final class LockedBlackDrawable extends ColorDrawable {
        LockedBlackDrawable() { super(OLED_BLACK); }
        @Override public void setColor(int color) {}
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public Drawable mutate() { return this; }
    }

    // Live ColorBlendr monochrome accent ramp
    private static volatile int sAccentLight     = 0xFFD4D4D4;
    private static volatile int sAccentMid       = 0xFFA8A8A8;
    private static volatile int sAccentBoxBorder = 0xFF464646;

    private static volatile boolean sNightMode         = true;
    private static volatile boolean sIsAmazon          = false;
    private static volatile boolean sIsFlipkart        = false;
    private static volatile boolean sIsZomato          = false;
    private static volatile boolean sIsDistrict        = false;
    private static volatile boolean sIsZomatoGroup     = false;
    private static volatile boolean sIsRapido          = false;
    private static volatile boolean sInPaymentActivity = false;
    private static volatile boolean sNativeMapStyled   = false;

    private static volatile Thread   sUiThread;
    private static volatile Class<?> sFkLottieCls;
    private static volatile float    sDensity = 3.5f;
    private static volatile int      sDp1     = 4;
    private static volatile int      sScreenW = 1440;
    private static volatile int      sScreenH = 3088;

    private static final AtomicInteger sHooksOk        = new AtomicInteger(0);
    private static final AtomicInteger sHooksFail      = new AtomicInteger(0);
    private static final AtomicBoolean sLoggedNative   = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedRn       = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedIcon     = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedFkLottie = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedAmzLock  = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedMap      = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedWebView  = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedJs       = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedHero     = new AtomicBoolean(false);
    private static final AtomicBoolean sLoggedErr      = new AtomicBoolean(false);

    private static final ThreadLocal<Boolean> sInOurEvalJs   = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> sInInternalSet = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> sInIconSample  = new ThreadLocal<>();

    // Zero-allocation UI-thread depth & save stacks
    private static int sSurfaceDrawDepth = 0;
    private static int sLottieSkipDepth  = 0;
    private static final boolean[] sSurfPushed   = new boolean[32];
    private static int sSurfTop = 0;
    private static final boolean[] sLottiePushed = new boolean[16];
    private static int sLottieTop = 0;

    private static final boolean[] sDrawMod       = new boolean[16];
    private static final int[]     sDrawOrigColor = new int[16];
    private static final Paint[]   sDrawBorder    = new Paint[16];
    private static int sDrawTop = 0;
    private static boolean sShapeDrawBorder = false;
    private static boolean sShapeIsCta      = false;

    // UI-thread-only caches (no lock contention)
    private static final WeakHashMap<Drawable, Integer> sIconClassCache         = new WeakHashMap<>();
    private static final WeakHashMap<Bitmap, Integer>   sBitmapClassCache       = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean>     sWatchedFkLotties       = new WeakHashMap<>();
    private static final WeakHashMap<Object, Boolean>   sStoppedLottieDrawables = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean>     sDarkenedMapViews       = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean>     sDarkenedTextures       = new WeakHashMap<>();

    private static final Map<Drawable, Integer> sPatchedGradSig =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final ConcurrentHashMap<Integer, String> sIdNameCache =
            new ConcurrentHashMap<>(256);
    private static final ConcurrentHashMap<Integer, Integer> sResDecisionCache =
            new ConcurrentHashMap<>(512);
    private static final WeakHashMap<WebView, Long> sLastInjectMs = new WeakHashMap<>();

    private static final Set<Class<?>> sHookedWebClients =
            Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<Class<?>> sHookedChromeClients =
            Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<Class<?>> sHookedComposeHosts =
            Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<Class<?>> sHookedLottieDrawables =
            Collections.newSetFromMap(new ConcurrentHashMap<>());

    // UI-thread-only reusable scratch objects
    private static final int[] sLoc = new int[2];
    private static final RectF sPathBounds = new RectF();
    private static final Paint sBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sCtaBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sBlackFillPaint = new Paint();
    private static final Paint sDarkMapFallbackPaint = new Paint();
    private static final PorterDuffColorFilter sLightIconFilter =
            new PorterDuffColorFilter(ICON_LIGHT, PorterDuff.Mode.SRC_IN);

    private static Bitmap sSampleBitmap;
    private static Canvas sSampleCanvas;
    private static final int[] sSamplePixels = new int[16 * 16];

    private static Method sWebViewEvalJsMethod;
    private static Method sLottieCancelMethod;
    private static Method sLottiePauseMethod;
    private static XC_MethodHook sClientInjectHook;
    private static XC_MethodHook sChromeProgressHook;
    private static Object sCachedMapStyleOptions;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        final String pkg = lpparam.packageName;
        final String proc = lpparam.processName != null ? lpparam.processName : pkg;

        sIsAmazon      = PKG_AMAZON.equals(pkg);
        sIsFlipkart    = PKG_FLIPKART.equals(pkg);
        sIsZomato      = PKG_ZOMATO.equals(pkg);
        sIsDistrict    = PKG_DISTRICT.equals(pkg);
        sIsZomatoGroup = sIsZomato || sIsDistrict;
        sIsRapido      = PKG_RAPIDO.equals(pkg);

        if (!sIsAmazon && !sIsFlipkart && !sIsZomatoGroup && !sIsRapido) return;
        if (!proc.equals(pkg)) return;

        try {
            Looper ml = Looper.getMainLooper();
            if (ml != null) sUiThread = ml.getThread();
        } catch (Throwable ignored) {}

        loadColorBlendrAccents();
        initMetricsAndPaints();

        hookLifecycleAndBars();
        hookResourcesAndThemes();
        hookHeaderContainersAndSurfaces(lpparam.classLoader);
        hookReactNativeComposeAndDrawables(lpparam.classLoader);
        hookReadableTextAndMonochromeIcons();
        if (sIsRapido) {
            hookRapidoGoogleMaps(lpparam.classLoader);
        }
        hookShopWebViews();

        String modeLabel = sIsRapido ? "RapidoLocked"
                : (sIsFlipkart ? "FlipkartEco"
                : (sIsDistrict ? "DistrictLocked"
                : (sIsZomato ? "ZomatoLocked" : "AmazonEco")));

        XposedBridge.log(TAG + "v2.3 active in " + proc
                + " (mode=" + modeLabel
                + " ok=" + sHooksOk.get() + " fail=" + sHooksFail.get()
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
            sDensity = 3.5f;
            sDp1 = 4;
        }
        sBorderPaint.setStyle(Paint.Style.STROKE);
        sBorderPaint.setStrokeWidth(sDp1);
        sBorderPaint.setColor(sAccentBoxBorder);

        sCtaBorderPaint.setStyle(Paint.Style.STROKE);
        sCtaBorderPaint.setStrokeWidth(sDp1);
        sCtaBorderPaint.setColor(CTA_BORDER);

        sBlackFillPaint.setStyle(Paint.Style.FILL);
        sBlackFillPaint.setColor(OLED_BLACK);

        ColorMatrix cm = new ColorMatrix(new float[]{
                -0.33f, -0.65f, -0.12f, 0f, 268f,
                -0.33f, -0.65f, -0.12f, 0f, 268f,
                -0.33f, -0.65f, -0.12f, 0f, 268f,
                0f,     0f,     0f,     1f, 0f
        });
        sDarkMapFallbackPaint.setColorFilter(new ColorMatrixColorFilter(cm));
    }

    private static void loadColorBlendrAccents() {
        try {
            Resources sys = Resources.getSystem();
            sAccentLight = toMonochrome(sys.getColor(android.R.color.system_accent1_200, null), 0xFFD4D4D4);
            sAccentMid   = toMonochrome(sys.getColor(android.R.color.system_accent1_300, null), 0xFFA8A8A8);
            int rawBorder = toMonochrome(sys.getColor(android.R.color.system_accent1_600, null), 0xFF464646);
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

    private static boolean isMainThread() {
        Thread ui = sUiThread;
        if (ui != null) return Thread.currentThread() == ui;
        Looper ml = Looper.getMainLooper();
        if (ml != null) {
            sUiThread = ml.getThread();
            return Thread.currentThread() == sUiThread;
        }
        return false;
    }

    private static boolean inSurfaceDraw() {
        return isMainThread() && sSurfaceDrawDepth > 0;
    }

    private static boolean inLottieSkip() {
        return isMainThread() && sLottieSkipDepth > 0;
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
    // Color & Geometry Helpers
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

    private static boolean isFullWidthBox(float w) {
        return w >= (sScreenW - 20f * sDensity);
    }

    private static boolean isSmallIconBox(float w, float h) {
        float minPx = 3f * sDensity;
        if (w < minPx || h < minPx) return false;
        if (w <= 56f * sDensity && h <= 56f * sDensity) return true;
        return w <= 115f * sDensity && h <= 38f * sDensity;
    }

    private static boolean isCardSizedBox(float w, float h) {
        float minW = 44f * sDensity;
        float minH = 26f * sDensity;
        return w >= minW && h >= minH && !isFullWidthBox(w);
    }

    private static boolean isBrightSaturatedCta(int c) {
        if ((c >>> 24) < 170) return false;
        int r = (c >>> 16) & 0xFF;
        int g = (c >>> 8) & 0xFF;
        int b = c & 0xFF;
        return luma(c) >= 145 && satDelta(c) >= 120 && r > 185 && g >= 110 && b < 120;
    }

    private static boolean isSaturatedBrandFill(int c) {
        if ((c >>> 24) < 150) return false;
        return satDelta(c) >= 52;
    }

    private static boolean isLightOrPastelSurface(int c) {
        if ((c >>> 24) < 35) return false;
        if (isBrightSaturatedCta(c)) return false;
        int y = luma(c);
        int d = satDelta(c);
        if (y >= 165 && d <= 42) return true;
        return y >= 160 && d <= 130;
    }

    private static int remapSurfaceColor(int color, boolean isCard, boolean forceFullBleedBlack) {
        final int alpha = color & 0xFF000000;
        if (alpha == 0) return color;

        if (forceFullBleedBlack && (alpha >>> 24) >= 60) {
            return alpha;
        }

        int y = luma(color);
        int d = satDelta(color);
        int out = color;

        if (sIsDistrict) {
            if (d <= 42 && y <= 84) {
                if (y <= 38 && !isCard) out = alpha;
                else out = alpha | (CARD_BG_DARK & 0x00FFFFFF);
            } else if (isCard && y >= 195 && d <= 38) {
                out = alpha | (CTA_DARK_BG & 0x00FFFFFF);
            } else if (isBrightSaturatedCta(color) || isSaturatedBrandFill(color)) {
                out = alpha | (CTA_DARK_BG & 0x00FFFFFF);
            }
        } else if (sIsZomato) {
            if (d <= 46 && y <= 88) {
                if (y <= 52 && !isCard) out = alpha;
                else out = alpha | (CARD_BG_DARK & 0x00FFFFFF);
            } else if (isCard && y >= 195 && d <= 38) {
                out = alpha | (CTA_DARK_BG & 0x00FFFFFF);
            } else if (isBrightSaturatedCta(color) || isSaturatedBrandFill(color)) {
                out = alpha | (CTA_DARK_BG & 0x00FFFFFF);
            }
        } else {
            if (isBrightSaturatedCta(color) || isSaturatedBrandFill(color)) {
                out = alpha | (CTA_DARK_BG & 0x00FFFFFF);
            } else if (isLightOrPastelSurface(color)) {
                out = alpha | ((isCard ? CARD_BG : OLED_BLACK) & 0x00FFFFFF);
            } else if (d <= 24 && y > 4 && y <= 58) {
                out = alpha | ((isCard ? CARD_BG : OLED_BLACK) & 0x00FFFFFF);
            }
        }

        if (out != color && sLoggedNative.compareAndSet(false, true)) {
            XposedBridge.log(TAG + "surface remap (" + hexRgb(color) + " -> " + hexRgb(out) + ")");
        }
        return out;
    }

    private static int remapTextColor(int color) {
        final int alpha = color & 0xFF000000;
        if (alpha == 0) return color;
        int y = luma(color);
        int d = satDelta(color);

        if (d >= 38) {
            return alpha | ((y >= 110 ? sAccentLight : sAccentMid) & 0x00FFFFFF);
        }
        if (y >= 145) return color;
        if (y <= 76) return alpha | (TEXT_PRIMARY & 0x00FFFFFF);
        return alpha | (TEXT_SECONDARY & 0x00FFFFFF);
    }

    private static int remapIconColor(int color) {
        final int alpha = color & 0xFF000000;
        if (alpha == 0) return color;
        int y = luma(color);
        int d = satDelta(color);
        if (y <= 120 && d <= 36) {
            return alpha | (ICON_LIGHT & 0x00FFFFFF);
        }
        if (d >= 42) {
            return alpha | ((y >= 110 ? sAccentLight : sAccentMid) & 0x00FFFFFF);
        }
        return color;
    }

    private static ColorStateList remapSurfaceCsl(ColorStateList csl, boolean isCard, boolean forceBlack) {
        if (csl == null) return null;
        if (!csl.isStateful()) {
            int orig = csl.getDefaultColor();
            int m = remapSurfaceColor(orig, isCard, forceBlack);
            return (m != orig) ? ColorStateList.valueOf(m) : csl;
        }
        int def = csl.getDefaultColor();
        int[] out = new int[COMMON_STATES.length];
        boolean changed = false;
        for (int i = 0; i < COMMON_STATES.length; i++) {
            int o = csl.getColorForState(COMMON_STATES[i], def);
            int m = remapSurfaceColor(o, isCard, forceBlack);
            out[i] = m;
            if (m != o) changed = true;
        }
        return changed ? new ColorStateList(COMMON_STATES, out) : csl;
    }

    private static ColorStateList remapTextCsl(ColorStateList csl) {
        if (csl == null) return null;
        if (!csl.isStateful()) {
            int orig = csl.getDefaultColor();
            int m = remapTextColor(orig);
            return (m != orig) ? ColorStateList.valueOf(m) : csl;
        }
        int def = csl.getDefaultColor();
        int[] out = new int[COMMON_STATES.length];
        boolean changed = false;
        for (int i = 0; i < COMMON_STATES.length; i++) {
            int o = csl.getColorForState(COMMON_STATES[i], def);
            int m = remapTextColor(o);
            out[i] = m;
            if (m != o) changed = true;
        }
        return changed ? new ColorStateList(COMMON_STATES, out) : csl;
    }

    private static ColorStateList remapIconCsl(ColorStateList csl) {
        if (csl == null) return null;
        if (!csl.isStateful()) {
            int orig = csl.getDefaultColor();
            int m = remapIconColor(orig);
            return (m != orig) ? ColorStateList.valueOf(m) : csl;
        }
        int def = csl.getDefaultColor();
        int[] out = new int[COMMON_STATES.length];
        boolean changed = false;
        for (int i = 0; i < COMMON_STATES.length; i++) {
            int o = csl.getColorForState(COMMON_STATES[i], def);
            int m = remapIconColor(o);
            out[i] = m;
            if (m != o) changed = true;
        }
        return changed ? new ColorStateList(COMMON_STATES, out) : csl;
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

    // -------------------------------------------------------------------------
    // Dynamic Header & Icon ID Detection (Amazon & Flipkart)
    // -------------------------------------------------------------------------
    private static String getEntryNameCached(View v) {
        int id = v.getId();
        if (id == View.NO_ID || (id >>> 24) < 0x70) return "";
        String cached = sIdNameCache.get(id);
        if (cached != null) return cached;
        try {
            String n = v.getResources().getResourceEntryName(id);
            if (n != null && !n.isEmpty()) {
                sIdNameCache.put(id, n);
                return n;
            }
        } catch (Resources.NotFoundException e) {
            sIdNameCache.put(id, "");
        } catch (Throwable ignored) {}
        return "";
    }

    private static boolean isAmazonSearchPill(View v) {
        return sIsAmazon && "chrome_search_edit_frame".equals(getEntryNameCached(v));
    }

    private static boolean isAmazonBlurView(View v) {
        return sIsAmazon && "blur_view".equals(getEntryNameCached(v));
    }

    private static boolean isAmazonSubnavWrapper(View v) {
        return sIsAmazon && "subnav_container".equals(getEntryNameCached(v));
    }

    private static boolean isAmazonMonochromeIcon(View v) {
        if (!sIsAmazon) return false;
        String n = getEntryNameCached(v);
        return n.equals("chrome_action_bar_search_icon")
                || n.equals("chrome_action_bar_camera_icon")
                || n.equals("chrome_voice_btn_icon")
                || n.equals("chrome_action_bar_scan_icon")
                || n.equals("chrome_action_bar_back_icon_image")
                || n.equals("chrome_action_bar_gear_icon")
                || n.equals("chrome_action_bar_notification_icon")
                || n.equals("glow_subnav_icon")
                || n.equals("icon_text_vsn_icon")
                || n.equals("bottom_tab_button_icon");
    }

    private static boolean isAmazonSolidBlackHeaderBand(View v) {
        if (!sIsAmazon || v == null) return false;
        String idName = getEntryNameCached(v);
        if ("chrome_search_edit_frame".equals(idName)
                || "glow_subnav_ingress".equals(idName)
                || "subnav_container".equals(idName)) {
            return false;
        }
        if (idName.equals("collapsible_top_container")
                || idName.equals("tiles_nav_bar")
                || idName.equals("tiles_nav_scrollable_container")
                || idName.equals("tiles_nav_scrollable_holder")
                || idName.equals("top_container")
                || idName.equals("configurable_action_bar_view")
                || idName.equals("chrome_search_box")
                || idName.equals("transparent_blur_container")
                || idName.equals("blur_view")
                || idName.equals("glow_sub_nav_bar_view")
                || idName.equals("container_glow_subnav")
                || idName.equals("subnav_bar")
                || idName.equals("subnav_scrollable_container")
                || idName.equals("subnav_scrollable_holder")) {
            return true;
        }
        String cls = v.getClass().getName();
        if (cls.startsWith("com.amazon.mShop.chrome.actionbar.view.ConfigurableActionBarView")
                || cls.startsWith("com.amazon.mShop.chrome.actionbar.view.ChromeSearchBoxView")
                || cls.startsWith("com.amazon.mShop.rendering.TransparentNav")
                || cls.endsWith("GlowSubNavBar")) {
            return true;
        }
        ViewParent p = v.getParent();
        if (p instanceof View) {
            String pName = getEntryNameCached((View) p);
            if ("configurable_action_bar_view".equals(pName)) return true;
        }
        return false;
    }

    private static boolean isPinnedHeaderChrome(View v) {
        if (v == null) return false;
        if (sIsAmazon) return isAmazonSolidBlackHeaderBand(v);
        if (sIsFlipkart) {
            String idName = getEntryNameCached(v);
            if (idName.equals("tab_bar") || idName.equals("bottom_bar_container_fixed_height")) return true;
            return v.getClass().getName().endsWith("FKReactToolbar");
        }
        return false;
    }

    private static void lockAmazonHeaderViewBlack(View v) {
        if (v == null || Boolean.TRUE.equals(sInInternalSet.get())) return;
        if (v.getBackground() instanceof LockedBlackDrawable) return;
        sInInternalSet.set(Boolean.TRUE);
        try {
            v.setBackground(new LockedBlackDrawable());
            if (sLoggedAmzLock.compareAndSet(false, true)) {
                XposedBridge.log(TAG + "Amazon header locked (#000000 on " + getEntryNameCached(v) + ")");
            }
        } catch (Throwable ignored) {
        } finally {
            sInInternalSet.remove();
        }
    }

    private static void styleAmazonSearchPill(View v) {
        if (v == null || Boolean.TRUE.equals(sInInternalSet.get())) return;
        sInInternalSet.set(Boolean.TRUE);
        try {
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(INPUT_BG);
            pill.setCornerRadius(24f * sDensity);
            pill.setStroke(sDp1, sAccentBoxBorder);
            v.setBackground(pill);
        } catch (Throwable ignored) {
        } finally {
            sInInternalSet.remove();
        }
    }

    private static void tintAmazonIconDrawable(ImageView iv) {
        if (iv == null) return;
        Drawable d = iv.getDrawable();
        if (d != null && d.getColorFilter() != sLightIconFilter) {
            try {
                d.mutate().setColorFilter(sLightIconFilter);
            } catch (Throwable ignored) {}
        }
    }

    // -------------------------------------------------------------------------
    // Flipkart Targeted R8 LottieDrawable & Header Kill (Zero Global View.draw)
    // -------------------------------------------------------------------------
    private static boolean isFlipkartHeaderSize(int w, int h) {
        return isFullWidthBox(w) && h >= Math.round(120f * sDensity);
    }

    private static void cancelAnimatorsInObject(Object obj) {
        if (obj == null) return;
        try {
            for (Class<?> c = obj.getClass(); c != null && c != Object.class && c != Drawable.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (ValueAnimator.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        ValueAnimator va = (ValueAnimator) f.get(obj);
                        if (va != null) {
                            va.cancel();
                            va.removeAllUpdateListeners();
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void stopFlipkartLottieDrawable(Drawable d) {
        if (d == null) return;
        if (!Boolean.TRUE.equals(sStoppedLottieDrawables.get(d))) {
            sStoppedLottieDrawables.put(d, Boolean.TRUE);
            try {
                if (d instanceof Animatable) ((Animatable) d).stop();
            } catch (Throwable ignored) {}
            cancelAnimatorsInObject(d);
        }
    }

    private static void hookObfuscatedLottieDrawableOnce(Drawable d) {
        if (d == null) return;
        Class<?> cls = d.getClass();
        String name = cls.getName();
        if (!name.startsWith("com.airbnb.lottie.")) return;
        if (!sHookedLottieDrawables.add(cls)) return;

        XC_MethodHook ldDrawKill = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                Drawable ld = (Drawable) param.thisObject;
                Rect b = ld.getBounds();
                int w = !b.isEmpty() ? b.width() : ld.getIntrinsicWidth();
                int h = !b.isEmpty() ? b.height() : ld.getIntrinsicHeight();
                if (Boolean.TRUE.equals(sStoppedLottieDrawables.get(ld)) || isFlipkartHeaderSize(w, h)) {
                    stopFlipkartLottieDrawable(ld);
                    Canvas c = (Canvas) param.args[0];
                    if (c != null) {
                        if (!b.isEmpty()) c.drawRect(b, sBlackFillPaint);
                        else c.drawRect(0f, 0f, w, h, sBlackFillPaint);
                    }
                    param.setResult(null);
                }
            }
        };
        safeHookIfDeclared(cls, "draw", new Class<?>[]{Canvas.class}, ldDrawKill);

        XC_MethodHook ldStartBlock = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                Drawable ld = (Drawable) param.thisObject;
                Rect b = ld.getBounds();
                int w = !b.isEmpty() ? b.width() : ld.getIntrinsicWidth();
                int h = !b.isEmpty() ? b.height() : ld.getIntrinsicHeight();
                if (Boolean.TRUE.equals(sStoppedLottieDrawables.get(ld)) || isFlipkartHeaderSize(w, h)) {
                    sStoppedLottieDrawables.put(ld, Boolean.TRUE);
                    param.setResult(null);
                }
            }
        };
        safeHookIfDeclared(cls, "start", new Class<?>[0], ldStartBlock);
        XposedBridge.log(TAG + "Flipkart obfuscated LottieDrawable hooked (" + cls.getSimpleName() + ")");
    }

    private static void killFlipkartHeaderLottieView(View v, int w, int h) {
        if (v == null || !isFlipkartHeaderSize(w, h)) return;
        if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            Drawable d = iv.getDrawable();
            if (d != null) {
                hookObfuscatedLottieDrawableOnce(d);
                stopFlipkartLottieDrawable(d);
            }
            sInInternalSet.set(Boolean.TRUE);
            try {
                iv.setImageDrawable(null);
            } catch (Throwable ignored) {
            } finally {
                sInInternalSet.remove();
            }
        }
        try {
            if (sLottieCancelMethod != null) sLottieCancelMethod.invoke(v);
            else if (sLottiePauseMethod != null) sLottiePauseMethod.invoke(v);
        } catch (Throwable ignored) {}
        if (!(v.getBackground() instanceof LockedBlackDrawable)) {
            sInInternalSet.set(Boolean.TRUE);
            try {
                v.setBackground(new LockedBlackDrawable());
            } catch (Throwable ignored) {
            } finally {
                sInInternalSet.remove();
            }
        }
        if (sLoggedFkLottie.compareAndSet(false, true)) {
            XposedBridge.log(TAG + "Flipkart header Lottie killed (w=" + w + " h=" + h + " isIV=" + (v instanceof ImageView) + ")");
        }
    }

    private static void watchFlipkartLottieView(View v) {
        if (v == null || Boolean.TRUE.equals(sWatchedFkLotties.get(v))) return;
        sWatchedFkLotties.put(v, Boolean.TRUE);
        if (v instanceof ImageView) {
            hookObfuscatedLottieDrawableOnce(((ImageView) v).getDrawable());
        }
        if (isFlipkartHeaderSize(v.getWidth(), v.getHeight())) {
            killFlipkartHeaderLottieView(v, v.getWidth(), v.getHeight());
        }
        v.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            if (!active()) return;
            int w = r - l, h = b - t;
            if (isFlipkartHeaderSize(w, h)) {
                killFlipkartHeaderLottieView(view, w, h);
            }
        });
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
    // Layer 1b: Resources, TypedArray, ColorStateList & Safe Zomato Canvas Hex Parser
    // -------------------------------------------------------------------------
    private static int remapResourceValue(int color) {
        final int alpha = color & 0xFF000000;
        if (alpha == 0) return color;
        final int rgb = color & 0x00FFFFFF;
        if (rgb == 0x000000 || rgb == 0xFFFFFF) return color;

        if (sIsDistrict) {
            int y = luma(color);
            int d = satDelta(color);
            if (d <= 42 && y <= 84) {
                if (y <= 38) return alpha;
                return alpha | (CARD_BG_DARK & 0x00FFFFFF);
            }
            return color;
        }

        if (sIsZomato) {
            int y = luma(color);
            int d = satDelta(color);
            if (d <= 46 && y <= 88) {
                if (y <= 52) return alpha;
                return alpha | (CARD_BG_DARK & 0x00FFFFFF);
            }
            return color;
        }

        return remapSurfaceColor(color, false, false);
    }

    private static int getResDecision(Resources res, int resId) {
        if (resId == 0 || (resId >>> 24) < 0x70) return RES_REMAP;
        Integer cached = sResDecisionCache.get(resId);
        if (cached != null) return cached;
        int dec = RES_REMAP;
        try {
            String n = res.getResourceEntryName(resId);
            if (n != null && (n.contains("white") || n.contains("transparent"))) {
                dec = RES_KEEP;
            }
        } catch (Throwable ignored) {}
        sResDecisionCache.put(resId, dec);
        return dec;
    }

    private static void hookResourcesAndThemes() {
        XC_MethodHook resColorHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!active()) return;
                Object r = param.getResult();
                if (!(r instanceof Integer)) return;
                int id = (Integer) param.args[0];
                if (getResDecision((Resources) param.thisObject, id) == RES_KEEP) return;
                int orig = (Integer) r;
                int mapped = remapResourceValue(orig);
                if (mapped != orig) param.setResult(mapped);
            }
        };
        safeHookMethod(Resources.class, "getColor", int.class, Resources.Theme.class, resColorHook);
        safeHookMethod(Resources.class, "getColor", int.class, resColorHook);

        safeHookMethod(TypedArray.class, "getColor", int.class, int.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!active()) return;
                Object r = param.getResult();
                if (!(r instanceof Integer)) return;
                int orig = (Integer) r;
                int defVal = (Integer) param.args[1];
                if (orig == defVal) return;
                int mapped = remapResourceValue(orig);
                if (mapped != orig) param.setResult(mapped);
            }
        });

        XC_MethodHook cslHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!active()) return;
                Object r = param.getResult();
                if (!(r instanceof Integer)) return;
                int orig = (Integer) r;
                int mapped = remapResourceValue(orig);
                if (mapped != orig) param.setResult(mapped);
            }
        };
        safeHookMethod(ColorStateList.class, "getColorForState", int[].class, int.class, cslHook);
        safeHookMethod(ColorStateList.class, "getDefaultColor", cslHook);

        if (sIsZomato) {
            safeHookMethod(Color.class, "parseColor", String.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    Object r = param.getResult();
                    if (!(r instanceof Integer)) return;
                    int orig = (Integer) r;
                    if ((orig >>> 24) < 245) return;
                    int y = luma(orig);
                    int d = satDelta(orig);
                    if (d <= 28 && y >= 8 && y <= 38) {
                        param.setResult(orig & 0xFF000000);
                    }
                }
            });
        }
    }

    // -------------------------------------------------------------------------
    // Layer 2: Dynamic Header Lockdown, Drawables & Gradients
    // -------------------------------------------------------------------------
    private static int[] remapGradientStops(int[] stops, boolean isCard, boolean fullWidth) {
        if (stops == null || stops.length == 0) return null;
        if (fullWidth) {
            int[] out = new int[stops.length];
            for (int i = 0; i < stops.length; i++) out[i] = (stops[i] & 0xFF000000);
            return out;
        }
        boolean hasRemappable = false;
        for (int c : stops) {
            if ((c >>> 24) < 25) continue;
            if (remapSurfaceColor(c, isCard, false) != c) hasRemappable = true;
        }
        if (!hasRemappable) return null;
        int[] out = new int[stops.length];
        for (int i = 0; i < stops.length; i++) {
            out[i] = remapSurfaceColor(stops[i], isCard, false);
        }
        return out;
    }

    private static void patchGradientDrawable(GradientDrawable gd) {
        if (gd == null) return;
        Rect b = gd.getBounds();
        ColorStateList csl = gd.getColor();
        int defColor = (csl != null) ? csl.getDefaultColor() : 0;
        int sig = (b.width() * 31) ^ defColor;
        if (!b.isEmpty()) {
            Integer prevSig = sPatchedGradSig.get(gd);
            if (prevSig != null && prevSig == sig) return;
        }

        boolean fullW = !b.isEmpty() && isFullWidthBox(b.width());
        boolean isCard = !fullW && hasGradientCorners(gd);
        boolean changed = false;
        boolean wasCta = false;

        sInInternalSet.set(Boolean.TRUE);
        try {
            if (csl != null) {
                wasCta = isBrightSaturatedCta(defColor) || isSaturatedBrandFill(defColor)
                        || (sIsZomatoGroup && isCard && luma(defColor) >= 195);
                ColorStateList mapped = remapSurfaceCsl(csl, isCard, fullW);
                if (mapped != csl) {
                    gd.setColor(mapped);
                    defColor = mapped.getDefaultColor();
                    changed = true;
                }
            }
            int[] stops = gd.getColors();
            if (stops != null && stops.length > 0) {
                int[] mappedStops = remapGradientStops(stops, isCard, fullW);
                if (mappedStops != null) {
                    gd.setColors(mappedStops);
                    changed = true;
                }
            }
            if (changed && isCard && (b.isEmpty() || isCardSizedBox(b.width(), b.height()))) {
                gd.setStroke(sDp1, wasCta ? CTA_BORDER : sAccentBoxBorder);
            }
            if (!b.isEmpty()) {
                sPatchedGradSig.put(gd, (b.width() * 31) ^ defColor);
            }
        } catch (Throwable ignored) {
        } finally {
            sInInternalSet.remove();
        }
    }

    private static void hookHeaderContainersAndSurfaces(ClassLoader cl) {
        XC_MethodHook bgDrawableHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                View v = (View) param.thisObject;
                if (isAmazonSearchPill(v)) {
                    param.setResult(null);
                    styleAmazonSearchPill(v);
                    return;
                }
                if (sIsAmazon && isAmazonSolidBlackHeaderBand(v)) {
                    if (v.getBackground() instanceof LockedBlackDrawable) {
                        param.setResult(null);
                        return;
                    }
                    param.args[0] = new LockedBlackDrawable();
                    return;
                }
                if (sIsAmazon && isAmazonSubnavWrapper(v) && param.args[0] != null) {
                    if (v.getBackground() instanceof LockedBlackDrawable) {
                        param.setResult(null);
                        return;
                    }
                    param.args[0] = new LockedBlackDrawable();
                    return;
                }
                if (sIsFlipkart && isPinnedHeaderChrome(v) && param.args[0] != null) {
                    Drawable cur = v.getBackground();
                    if (cur instanceof ColorDrawable && ((ColorDrawable) cur).getColor() == OLED_BLACK) {
                        param.setResult(null);
                        return;
                    }
                    sInInternalSet.set(Boolean.TRUE);
                    try {
                        param.args[0] = new ColorDrawable(OLED_BLACK);
                    } finally {
                        sInInternalSet.remove();
                    }
                }
            }
        };
        safeHookMethod(View.class, "setBackground", Drawable.class, bgDrawableHook);
        safeHookMethod(View.class, "setBackgroundDrawable", Drawable.class, bgDrawableHook);

        safeHookMethod(View.class, "setBackgroundColor", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                View v = (View) param.thisObject;
                if (isAmazonSearchPill(v)) {
                    param.setResult(null);
                    styleAmazonSearchPill(v);
                    return;
                }
                if (sIsAmazon && isAmazonSolidBlackHeaderBand(v)) {
                    param.setResult(null);
                    lockAmazonHeaderViewBlack(v);
                    return;
                }
                if (sIsAmazon && isAmazonSubnavWrapper(v)) {
                    int orig = (Integer) param.args[0];
                    if ((orig >>> 24) >= 35) {
                        param.args[0] = OLED_BLACK;
                    }
                    return;
                }
                int orig = (Integer) param.args[0];
                int mapped = remapSurfaceColor(orig, false, isPinnedHeaderChrome(v));
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(View.class, "setBackgroundTintList", ColorStateList.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                ColorStateList orig = (ColorStateList) param.args[0];
                if (orig == null) return;
                View v = (View) param.thisObject;
                if (sIsAmazon && (isAmazonSolidBlackHeaderBand(v) || isAmazonSubnavWrapper(v))) {
                    param.args[0] = ColorStateList.valueOf(OLED_BLACK);
                    return;
                }
                boolean forceBlack = isPinnedHeaderChrome(v);
                String cls = v.getClass().getName();
                boolean isButton = cls.contains("Button") || cls.contains("ZTag");
                boolean isCard = !forceBlack && (isButton
                        || ((v.getBackground() instanceof GradientDrawable)
                            && hasGradientCorners((GradientDrawable) v.getBackground())));
                ColorStateList mapped = remapSurfaceCsl(orig, isCard, forceBlack);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        if (sIsAmazon) {
            Class<?> tnavCtrl = XposedHelpers.findClassIfExists("com.amazon.mShop.chrome.TransparentNavControllerImpl", cl);
            safeHookAllIfPresent(tnavCtrl, "evaluateForTransparentNav", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (active()) param.setResult(null);
                }
            });
            Class<?> tnavWwCtrl = XposedHelpers.findClassIfExists("com.amazon.mShop.rendering.TransparentNavWWViewController", cl);
            safeHookAllIfPresent(tnavWwCtrl, "initializeTransparentNavWWViewController", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (active()) param.setResult(null);
                }
            });

            safeHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    View v = (View) param.thisObject;
                    if (isAmazonSearchPill(v)) {
                        styleAmazonSearchPill(v);
                    } else if (isAmazonSolidBlackHeaderBand(v)) {
                        lockAmazonHeaderViewBlack(v);
                    } else if (isAmazonSubnavWrapper(v) && v.getBackground() != null) {
                        lockAmazonHeaderViewBlack(v);
                    } else if (v instanceof ImageView && isAmazonMonochromeIcon(v)) {
                        tintAmazonIconDrawable((ImageView) v);
                    }
                }
            });

            safeHookMethod(View.class, "onDraw", Canvas.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    View v = (View) param.thisObject;
                    if (!isAmazonBlurView(v)) return;
                    try { v.setRenderEffect(null); } catch (Throwable ignored) {}
                    Canvas c = (Canvas) param.args[0];
                    if (c != null) {
                        c.drawRect(0f, 0f, v.getWidth(), v.getHeight(), sBlackFillPaint);
                    }
                    param.setResult(null);
                }
            });
        }

        // ColorDrawable
        XC_MethodHook cdSetHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                if (param.thisObject instanceof LockedBlackDrawable) return;
                int orig = (Integer) param.args[0];
                int mapped = remapSurfaceColor(orig, false, false);
                if (mapped != orig) param.args[0] = mapped;
            }
        };
        safeHookCtor(ColorDrawable.class, int.class, cdSetHook);
        safeHookMethod(ColorDrawable.class, "setColor", int.class, cdSetHook);
        safeHookMethod(ColorDrawable.class, "draw", Canvas.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || param.thisObject instanceof LockedBlackDrawable) return;
                ColorDrawable cd = (ColorDrawable) param.thisObject;
                Rect b = cd.getBounds();
                boolean fullW = !b.isEmpty() && isFullWidthBox(b.width());
                int orig = cd.getColor();
                int mapped = remapSurfaceColor(orig, false, fullW);
                if (mapped != orig) {
                    sInInternalSet.set(Boolean.TRUE);
                    try { cd.setColor(mapped); } finally { sInInternalSet.remove(); }
                }
            }
        });

        // GradientDrawable
        safeHookMethod(GradientDrawable.class, "setColor", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                GradientDrawable gd = (GradientDrawable) param.thisObject;
                int orig = (Integer) param.args[0];
                Rect b = gd.getBounds();
                boolean fullW = !b.isEmpty() && isFullWidthBox(b.width());
                boolean isCard = !fullW && hasGradientCorners(gd);
                boolean wasCta = isBrightSaturatedCta(orig) || isSaturatedBrandFill(orig)
                        || (sIsZomatoGroup && isCard && luma(orig) >= 195);
                int mapped = remapSurfaceColor(orig, isCard, fullW);
                if (mapped != orig) {
                    param.args[0] = mapped;
                    if (isCard) {
                        try { gd.setStroke(sDp1, wasCta ? CTA_BORDER : sAccentBoxBorder); } catch (Throwable ignored) {}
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
                Rect b = gd.getBounds();
                boolean fullW = !b.isEmpty() && isFullWidthBox(b.width());
                boolean isCard = !fullW && hasGradientCorners(gd);
                int def = orig.getDefaultColor();
                boolean wasCta = isBrightSaturatedCta(def) || isSaturatedBrandFill(def)
                        || (sIsZomatoGroup && isCard && luma(def) >= 195);
                ColorStateList mapped = remapSurfaceCsl(orig, isCard, fullW);
                if (mapped != orig) {
                    param.args[0] = mapped;
                    if (isCard) {
                        try { gd.setStroke(sDp1, wasCta ? CTA_BORDER : sAccentBoxBorder); } catch (Throwable ignored) {}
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
                Rect b = gd.getBounds();
                boolean fullW = !b.isEmpty() && isFullWidthBox(b.width());
                boolean isCard = !fullW && hasGradientCorners(gd);
                int[] mapped = remapGradientStops(orig, isCard, fullW);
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
                patchGradientDrawable((GradientDrawable) param.thisObject);
            }
        });

        // LinearGradient ctors
        safeHookCtor(LinearGradient.class,
                float.class, float.class, float.class, float.class,
                int[].class, float[].class, Shader.TileMode.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!active() || inLottieSkip()) return;
                        float x0 = (Float) param.args[0], x1 = (Float) param.args[2];
                        float y0 = (Float) param.args[1], y1 = (Float) param.args[3];
                        boolean fullW = isFullWidthBox(Math.abs(x1 - x0)) || (inSurfaceDraw() && Math.abs(y1 - y0) >= 80f * sDensity);
                        int[] mapped = remapGradientStops((int[]) param.args[4], false, fullW);
                        if (mapped != null) param.args[4] = mapped;
                    }
                });

        safeHookCtor(LinearGradient.class,
                float.class, float.class, float.class, float.class,
                int.class, int.class, Shader.TileMode.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!active() || inLottieSkip()) return;
                        float x0 = (Float) param.args[0], x1 = (Float) param.args[2];
                        float y0 = (Float) param.args[1], y1 = (Float) param.args[3];
                        boolean fullW = isFullWidthBox(Math.abs(x1 - x0)) || (inSurfaceDraw() && Math.abs(y1 - y0) >= 80f * sDensity);
                        int[] mapped = remapGradientStops(new int[]{(Integer) param.args[4], (Integer) param.args[5]}, false, fullW);
                        if (mapped != null) {
                            param.args[4] = mapped[0];
                            param.args[5] = mapped[1];
                        }
                    }
                });

        Class<?> cardCls = XposedHelpers.findClassIfExists("androidx.cardview.widget.CardView", cl);
        if (cardCls != null) {
            safeHookIfDeclared(cardCls, "setCardBackgroundColor", new Class<?>[]{int.class}, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    int orig = (Integer) param.args[0];
                    int mapped = remapSurfaceColor(orig, true, false);
                    if (mapped != orig) param.args[0] = mapped;
                }
            });
            safeHookIfDeclared(cardCls, "setCardBackgroundColor", new Class<?>[]{ColorStateList.class}, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    ColorStateList orig = (ColorStateList) param.args[0];
                    ColorStateList mapped = remapSurfaceCsl(orig, true, false);
                    if (mapped != orig) param.args[0] = mapped;
                }
            });
        }
    }

    // -------------------------------------------------------------------------
    // Layer 3: Zero-Allocation Canvas/Compose Hooks + Dynamic Flipkart R8 Lottie Kill
    // -------------------------------------------------------------------------
    private static void wrapSurfaceDraw(Class<?> cls, String methodName) {
        if (cls == null) return;
        safeHookIfDeclared(cls, methodName, new Class<?>[]{Canvas.class}, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!isMainThread()) return;
                int idx = sSurfTop++;
                boolean p = active();
                if (idx < 32) sSurfPushed[idx] = p;
                if (p) sSurfaceDrawDepth++;
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!isMainThread()) return;
                int idx = --sSurfTop;
                if (idx < 0) { sSurfTop = 0; return; }
                if (idx < 32 && sSurfPushed[idx] && sSurfaceDrawDepth > 0) {
                    sSurfaceDrawDepth--;
                }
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
                Rect b = d.getBounds();
                boolean fullW = !b.isEmpty() && isFullWidthBox(b.width());
                int mapped = remapSurfaceColor(orig, !fullW, fullW);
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

    private static boolean shouldInterceptCanvasShapesUi() {
        return sNightMode && !sInPaymentActivity && sLottieSkipDepth == 0
                && (sSurfaceDrawDepth > 0 || sIsRapido)
                && !Boolean.TRUE.equals(sInIconSample.get());
    }

    private static int resolveShapePaint(Paint p, float w, float h, boolean allowBorder) {
        sShapeDrawBorder = false;
        sShapeIsCta = false;
        int orig = p.getColor();
        if (p.getShader() != null) return orig;
        BlendMode bm = p.getBlendMode();
        if (p.getXfermode() != null || (bm != null && bm != BlendMode.SRC_OVER)) {
            return orig;
        }
        int alpha = orig & 0xFF000000;
        if (alpha == 0) return orig;

        if (sIsZomato) {
            if (p.getStyle() == Paint.Style.STROKE) {
                int y = luma(orig), d = satDelta(orig);
                if ((d <= 36 && y >= 38 && y <= 125) || d >= 48) {
                    return alpha | (sAccentBoxBorder & 0x00FFFFFF);
                }
                return orig;
            }
            if ((alpha >>> 24) < 240) return orig;
            int y = luma(orig), d = satDelta(orig);
            if (d <= 42 && y >= 6 && y <= 76) {
                boolean fullW = isFullWidthBox(w);
                boolean card = allowBorder && !fullW && isCardSizedBox(w, h);
                if (fullW) return OLED_BLACK;
                if (card) {
                    sShapeDrawBorder = true;
                    return CARD_BG_DARK;
                }
                return (y <= 54) ? OLED_BLACK : CARD_BG_DARK;
            }
            return orig;
        }

        if (isSmallIconBox(w, h)) {
            return remapIconColor(orig);
        }

        if (p.getStyle() == Paint.Style.STROKE) {
            int y = luma(orig), d = satDelta(orig);
            if ((sIsDistrict && d <= 36 && y >= 38 && y <= 125)
                    || (!sIsDistrict && d <= 38 && y >= 155)
                    || d >= 48) {
                return alpha | (sAccentBoxBorder & 0x00FFFFFF);
            }
            return orig;
        }

        boolean fullW = isFullWidthBox(w);
        boolean card = allowBorder && !fullW && isCardSizedBox(w, h);
        boolean isCta = !fullW && (isBrightSaturatedCta(orig) || isSaturatedBrandFill(orig)
                || (sIsDistrict && card && luma(orig) >= 195));
        int mapped = remapSurfaceColor(orig, card, fullW);

        if (mapped != orig && card) {
            sShapeDrawBorder = true;
            sShapeIsCta = isCta;
        }
        return mapped;
    }

    private static void installCanvasShapeHooksOnClass(Class<?> canvasCls) {
        if (canvasCls == null) return;

        XC_MethodHook drawColorHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!isMainThread() || !active()) return;
                int orig = (Integer) param.args[0];
                int mapped = remapSurfaceColor(orig, false, false);
                if (mapped != orig) param.args[0] = mapped;
            }
        };
        safeHookIfDeclared(canvasCls, "drawColor", new Class<?>[]{int.class}, drawColorHook);
        safeHookIfDeclared(canvasCls, "drawColor", new Class<?>[]{int.class, PorterDuff.Mode.class}, drawColorHook);
        safeHookIfDeclared(canvasCls, "drawColor", new Class<?>[]{int.class, BlendMode.class}, drawColorHook);

        safeHookIfDeclared(canvasCls, "drawRect",
                new Class<?>[]{float.class, float.class, float.class, float.class, Paint.class},
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = sDrawTop++;
                        if (idx >= 16) return;
                        sDrawMod[idx] = false;
                        if (!shouldInterceptCanvasShapesUi()) return;
                        Paint p = (Paint) param.args[4];
                        if (p == null || p == sBorderPaint || p == sCtaBorderPaint || p == sBlackFillPaint) return;
                        float w = Math.abs((Float) param.args[2] - (Float) param.args[0]);
                        float h = Math.abs((Float) param.args[3] - (Float) param.args[1]);
                        int orig = p.getColor();
                        int mapped = resolveShapePaint(p, w, h, false);
                        if (mapped != orig) {
                            sDrawMod[idx] = true;
                            sDrawOrigColor[idx] = orig;
                            sDrawBorder[idx] = null;
                            p.setColor(mapped);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = --sDrawTop;
                        if (idx < 0) { sDrawTop = 0; return; }
                        if (idx >= 16 || !sDrawMod[idx]) return;
                        Paint p = (Paint) param.args[4];
                        if (p != null) p.setColor(sDrawOrigColor[idx]);
                    }
                });

        safeHookIfDeclared(canvasCls, "drawRect",
                new Class<?>[]{RectF.class, Paint.class},
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = sDrawTop++;
                        if (idx >= 16) return;
                        sDrawMod[idx] = false;
                        if (!shouldInterceptCanvasShapesUi()) return;
                        RectF r = (RectF) param.args[0];
                        Paint p = (Paint) param.args[1];
                        if (r == null || p == null || p == sBorderPaint || p == sCtaBorderPaint || p == sBlackFillPaint) return;
                        int orig = p.getColor();
                        int mapped = resolveShapePaint(p, r.width(), r.height(), false);
                        if (mapped != orig) {
                            sDrawMod[idx] = true;
                            sDrawOrigColor[idx] = orig;
                            sDrawBorder[idx] = null;
                            p.setColor(mapped);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = --sDrawTop;
                        if (idx < 0) { sDrawTop = 0; return; }
                        if (idx >= 16 || !sDrawMod[idx]) return;
                        Paint p = (Paint) param.args[1];
                        if (p != null) p.setColor(sDrawOrigColor[idx]);
                    }
                });

        safeHookIfDeclared(canvasCls, "drawRoundRect",
                new Class<?>[]{float.class, float.class, float.class, float.class, float.class, float.class, Paint.class},
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = sDrawTop++;
                        if (idx >= 16) return;
                        sDrawMod[idx] = false;
                        if (!shouldInterceptCanvasShapesUi()) return;
                        Paint p = (Paint) param.args[6];
                        if (p == null || p == sBorderPaint || p == sCtaBorderPaint || p == sBlackFillPaint) return;
                        float w = Math.abs((Float) param.args[2] - (Float) param.args[0]);
                        float h = Math.abs((Float) param.args[3] - (Float) param.args[1]);
                        int orig = p.getColor();
                        int mapped = resolveShapePaint(p, w, h, true);
                        if (mapped != orig) {
                            sDrawMod[idx] = true;
                            sDrawOrigColor[idx] = orig;
                            sDrawBorder[idx] = sShapeDrawBorder ? (sShapeIsCta ? sCtaBorderPaint : sBorderPaint) : null;
                            p.setColor(mapped);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = --sDrawTop;
                        if (idx < 0) { sDrawTop = 0; return; }
                        if (idx >= 16 || !sDrawMod[idx]) return;
                        Paint p = (Paint) param.args[6];
                        if (p != null) p.setColor(sDrawOrigColor[idx]);
                        Paint bp = sDrawBorder[idx];
                        sDrawBorder[idx] = null;
                        if (bp != null) {
                            ((Canvas) param.thisObject).drawRoundRect(
                                    (Float) param.args[0], (Float) param.args[1],
                                    (Float) param.args[2], (Float) param.args[3],
                                    (Float) param.args[4], (Float) param.args[5], bp);
                        }
                    }
                });

        safeHookIfDeclared(canvasCls, "drawRoundRect",
                new Class<?>[]{RectF.class, float.class, float.class, Paint.class},
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = sDrawTop++;
                        if (idx >= 16) return;
                        sDrawMod[idx] = false;
                        if (!shouldInterceptCanvasShapesUi()) return;
                        RectF r = (RectF) param.args[0];
                        Paint p = (Paint) param.args[3];
                        if (r == null || p == null || p == sBorderPaint || p == sCtaBorderPaint || p == sBlackFillPaint) return;
                        int orig = p.getColor();
                        int mapped = resolveShapePaint(p, r.width(), r.height(), true);
                        if (mapped != orig) {
                            sDrawMod[idx] = true;
                            sDrawOrigColor[idx] = orig;
                            sDrawBorder[idx] = sShapeDrawBorder ? (sShapeIsCta ? sCtaBorderPaint : sBorderPaint) : null;
                            p.setColor(mapped);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = --sDrawTop;
                        if (idx < 0) { sDrawTop = 0; return; }
                        if (idx >= 16 || !sDrawMod[idx]) return;
                        Paint p = (Paint) param.args[3];
                        if (p != null) p.setColor(sDrawOrigColor[idx]);
                        Paint bp = sDrawBorder[idx];
                        sDrawBorder[idx] = null;
                        if (bp != null) {
                            ((Canvas) param.thisObject).drawRoundRect(
                                    (RectF) param.args[0], (Float) param.args[1], (Float) param.args[2], bp);
                        }
                    }
                });

        safeHookIfDeclared(canvasCls, "drawPath",
                new Class<?>[]{Path.class, Paint.class},
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = sDrawTop++;
                        if (idx >= 16) return;
                        sDrawMod[idx] = false;
                        if (!shouldInterceptCanvasShapesUi()) return;
                        Path path = (Path) param.args[0];
                        Paint p = (Paint) param.args[1];
                        if (path == null || p == null || p == sBorderPaint || p == sCtaBorderPaint || p == sBlackFillPaint) return;
                        path.computeBounds(sPathBounds, true);
                        int orig = p.getColor();
                        int mapped = resolveShapePaint(p, sPathBounds.width(), sPathBounds.height(), true);
                        if (mapped != orig) {
                            sDrawMod[idx] = true;
                            sDrawOrigColor[idx] = orig;
                            sDrawBorder[idx] = sShapeDrawBorder ? (sShapeIsCta ? sCtaBorderPaint : sBorderPaint) : null;
                            p.setColor(mapped);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = --sDrawTop;
                        if (idx < 0) { sDrawTop = 0; return; }
                        if (idx >= 16 || !sDrawMod[idx]) return;
                        Paint p = (Paint) param.args[1];
                        if (p != null) p.setColor(sDrawOrigColor[idx]);
                        Paint bp = sDrawBorder[idx];
                        sDrawBorder[idx] = null;
                        if (bp != null) {
                            ((Canvas) param.thisObject).drawPath((Path) param.args[0], bp);
                        }
                    }
                });

        safeHookIfDeclared(canvasCls, "drawCircle",
                new Class<?>[]{float.class, float.class, float.class, Paint.class},
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = sDrawTop++;
                        if (idx >= 16) return;
                        sDrawMod[idx] = false;
                        if (!shouldInterceptCanvasShapesUi()) return;
                        Paint p = (Paint) param.args[3];
                        if (p == null || p == sBorderPaint || p == sCtaBorderPaint || p == sBlackFillPaint) return;
                        float d = (Float) param.args[2] * 2f;
                        int orig = p.getColor();
                        int mapped = resolveShapePaint(p, d, d, true);
                        if (mapped != orig) {
                            sDrawMod[idx] = true;
                            sDrawOrigColor[idx] = orig;
                            sDrawBorder[idx] = sShapeDrawBorder ? (sShapeIsCta ? sCtaBorderPaint : sBorderPaint) : null;
                            p.setColor(mapped);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = --sDrawTop;
                        if (idx < 0) { sDrawTop = 0; return; }
                        if (idx >= 16 || !sDrawMod[idx]) return;
                        Paint p = (Paint) param.args[3];
                        if (p != null) p.setColor(sDrawOrigColor[idx]);
                        Paint bp = sDrawBorder[idx];
                        sDrawBorder[idx] = null;
                        if (bp != null) {
                            ((Canvas) param.thisObject).drawCircle(
                                    (Float) param.args[0], (Float) param.args[1], (Float) param.args[2], bp);
                        }
                    }
                });
    }

    private static void hookReactNativeComposeAndDrawables(ClassLoader cl) {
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
        if (!sIsZomatoGroup) {
            wrapSurfaceDraw(RippleDrawable.class, "draw");
            wrapSurfaceDraw(LayerDrawable.class, "draw");
        }

        if (sIsRapido) {
            Class<?> composeCls = XposedHelpers.findClassIfExists("androidx.compose.ui.platform.AndroidComposeView", cl);
            if (composeCls != null) wrapSurfaceDraw(composeCls, "dispatchDraw");
        }

        if (sIsZomato) {
            final Class<?> composeViewCls = XposedHelpers.findClassIfExists("androidx.compose.ui.platform.ComposeView", cl);
            if (composeViewCls != null) {
                safeHookMethod(ViewGroup.class, "onViewAdded", View.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!composeViewCls.isInstance(param.thisObject)) return;
                        View child = (View) param.args[0];
                        if (child == null) return;
                        Class<?> childCls = child.getClass();
                        if (childCls.getName().startsWith("androidx.compose.ui.platform.")
                                && sHookedComposeHosts.add(childCls)) {
                            wrapSurfaceDraw(childCls, "dispatchDraw");
                            XposedBridge.log(TAG + "Zomato Compose host hooked (" + childCls.getSimpleName() + ")");
                        }
                    }
                });
            }
        }

        if (sIsFlipkart) {
            // Dynamically catch WrappedLottieAnimationView & its R8-obfuscated LottieDrawable (ZERO View.draw hook!)
            sFkLottieCls = XposedHelpers.findClassIfExists(
                    "com.airbnb.android.react.lottie.WrappedLottieAnimationView", cl);
            Class<?> baseLottie = XposedHelpers.findClassIfExists(
                    "com.airbnb.lottie.LottieAnimationView", cl);

            if (baseLottie != null) {
                try { sLottieCancelMethod = baseLottie.getMethod("cancelAnimation"); } catch (Throwable ignored) {}
                try { sLottiePauseMethod = baseLottie.getMethod("pauseAnimation"); } catch (Throwable ignored) {}
                XC_MethodHook lottiePlayBlock = new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!active()) return;
                        View v = (View) param.thisObject;
                        if (sFkLottieCls != null && sFkLottieCls.isInstance(v)) {
                            watchFlipkartLottieView(v);
                            if (isFlipkartHeaderSize(v.getWidth(), v.getHeight())) {
                                killFlipkartHeaderLottieView(v, v.getWidth(), v.getHeight());
                                param.setResult(null);
                            }
                        }
                    }
                };
                safeHookIfDeclared(baseLottie, "playAnimation", new Class<?>[0], lottiePlayBlock);
                safeHookIfDeclared(baseLottie, "resumeAnimation", new Class<?>[0], lottiePlayBlock);
            }

            if (sFkLottieCls != null) {
                safeHookMethod(ViewGroup.class, "onViewAdded", View.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        View child = (View) param.args[0];
                        if (child != null && sFkLottieCls.isInstance(child)) {
                            watchFlipkartLottieView(child);
                        }
                    }
                });

                safeHookMethod(ImageView.class, "setImageDrawable", Drawable.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!active() || Boolean.TRUE.equals(sInInternalSet.get())) return;
                        ImageView iv = (ImageView) param.thisObject;
                        if (!sFkLottieCls.isInstance(iv)) return;
                        Drawable d = (Drawable) param.args[0];
                        if (d != null) hookObfuscatedLottieDrawableOnce(d);
                        if (isFlipkartHeaderSize(iv.getWidth(), iv.getHeight())) {
                            if (d != null) stopFlipkartLottieDrawable(d);
                            param.args[0] = null;
                        }
                    }
                });
            }

            Class<?> fkGradView = XposedHelpers.findClassIfExists(
                    "com.flipkart.reactuimodules.reusableviews.lineargradient.LinearGradientView", cl);
            if (fkGradView != null) {
                safeHookIfDeclared(fkGradView, "onDraw", new Class<?>[]{Canvas.class}, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = sSurfTop++;
                        boolean pushed = false;
                        if (active()) {
                            View v = (View) param.thisObject;
                            Canvas c = (Canvas) param.args[0];
                            if (c != null && isFullWidthBox(v.getWidth())) {
                                c.drawRect(0f, 0f, v.getWidth(), v.getHeight(), sBlackFillPaint);
                                param.setResult(null);
                            } else {
                                sSurfaceDrawDepth++;
                                pushed = true;
                            }
                        }
                        if (idx < 32) sSurfPushed[idx] = pushed;
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = --sSurfTop;
                        if (idx < 0) { sSurfTop = 0; return; }
                        if (idx < 32 && sSurfPushed[idx] && sSurfaceDrawDepth > 0) {
                            sSurfaceDrawDepth--;
                        }
                    }
                });
            }
        } else {
            Class<?> lottieCls = XposedHelpers.findClassIfExists("com.airbnb.lottie.LottieAnimationView", cl);
            if (lottieCls != null) {
                safeHookIfDeclared(lottieCls, "onDraw", new Class<?>[]{Canvas.class}, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = sLottieTop++;
                        if (idx < 16) sLottiePushed[idx] = true;
                        sLottieSkipDepth++;
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!isMainThread()) return;
                        int idx = --sLottieTop;
                        if (idx < 0) { sLottieTop = 0; return; }
                        if (idx < 16 && sLottiePushed[idx] && sLottieSkipDepth > 0) {
                            sLottieSkipDepth--;
                        }
                    }
                });
            }
        }

        installCanvasShapeHooksOnClass(Canvas.class);
        installCanvasShapeHooksOnClass(XposedHelpers.findClassIfExists("android.graphics.BaseRecordingCanvas", null));
    }

    // -------------------------------------------------------------------------
    // Layer 4: Contrast-Safe Readable Text + Bitmap-Cached Monochrome Icons
    // -------------------------------------------------------------------------
    private static boolean isBackgroundContainerDrawable(Drawable d) {
        return d instanceof GradientDrawable
                || d instanceof ColorDrawable
                || d instanceof ShapeDrawable
                || d instanceof RippleDrawable
                || d instanceof LayerDrawable
                || d instanceof InsetDrawable
                || d instanceof StateListDrawable;
    }

    private static int classifySmallDarkIcon(Drawable d, int drawW, int drawH) {
        if (d == null || sIsZomatoGroup || !isMainThread()) return ICON_KEEP;

        int w = (drawW > 0) ? drawW : d.getIntrinsicWidth();
        int h = (drawH > 0) ? drawH : d.getIntrinsicHeight();
        if (!isSmallIconBox(w, h)) return ICON_KEEP;

        Drawable cur = d.getCurrent();
        if (cur == null || isBackgroundContainerDrawable(cur)) return ICON_KEEP;

        Integer cached = sIconClassCache.get(cur);
        if (cached != null) return cached;

        Bitmap origBm = (cur instanceof BitmapDrawable) ? ((BitmapDrawable) cur).getBitmap() : null;
        if (origBm != null) {
            Integer bmCached = sBitmapClassCache.get(origBm);
            if (bmCached != null) {
                sIconClassCache.put(cur, bmCached);
                return bmCached;
            }
        }

        int result = ICON_KEEP;
        sInIconSample.set(Boolean.TRUE);
        Bitmap hwCopy = null;
        try {
            int opaque = 0;
            int darkOrMonoBrand = 0;
            boolean isWideLogo = (w > 56f * sDensity && h <= 38f * sDensity);

            if (cur instanceof BitmapDrawable) {
                Bitmap bm = origBm;
                if (bm == null || bm.isRecycled()) {
                    sIconClassCache.put(cur, ICON_KEEP);
                    return ICON_KEEP;
                }
                if (bm.getConfig() == Bitmap.Config.HARDWARE) {
                    if (bm.getWidth() <= Math.round(140f * sDensity) && bm.getHeight() <= Math.round(70f * sDensity)) {
                        hwCopy = bm.copy(Bitmap.Config.ARGB_8888, false);
                        bm = hwCopy;
                    } else {
                        sBitmapClassCache.put(origBm, ICON_KEEP);
                        sIconClassCache.put(cur, ICON_KEEP);
                        return ICON_KEEP;
                    }
                }
                if (bm != null) {
                    int bw = bm.getWidth(), bh = bm.getHeight();
                    if (bw > 0 && bh > 0 && bw <= Math.round(140f * sDensity) && bh <= Math.round(70f * sDensity)) {
                        int stepX = Math.max(1, bw / 10);
                        int stepY = Math.max(1, bh / 10);
                        for (int y = 0; y < bh; y += stepY) {
                            for (int x = 0; x < bw; x += stepX) {
                                int px = bm.getPixel(x, y);
                                if ((px >>> 24) < 60) continue;
                                opaque++;
                                if ((luma(px) <= 115 && satDelta(px) <= 45) || (isWideLogo && luma(px) <= 135)) {
                                    darkOrMonoBrand++;
                                }
                            }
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
                    if (luma(px) <= 115 && satDelta(px) <= 45) darkOrMonoBrand++;
                }
            }

            if (opaque >= 3 && (darkOrMonoBrand * 100 >= opaque * 75)) {
                result = ICON_DARK_MONO;
            }
        } catch (Throwable ignored) {
            result = ICON_KEEP;
        } finally {
            if (hwCopy != null && !hwCopy.isRecycled()) {
                try { hwCopy.recycle(); } catch (Throwable ignored) {}
            }
            sInIconSample.remove();
        }

        if (origBm != null) sBitmapClassCache.put(origBm, result);
        sIconClassCache.put(cur, result);
        return result;
    }

    private static void liftIconDrawableIfDark(Drawable d, int drawW, int drawH) {
        if (d == null || sIsZomatoGroup) return;
        Drawable cur = d.getCurrent();
        if (cur == null || isBackgroundContainerDrawable(cur)) return;
        if (cur.getColorFilter() == sLightIconFilter || cur.getColorFilter() != null) return;
        if (classifySmallDarkIcon(d, drawW, drawH) == ICON_DARK_MONO) {
            cur.setColorFilter(sLightIconFilter);
            if (sLoggedIcon.compareAndSet(false, true)) {
                XposedBridge.log(TAG + "dark monochrome icon lifted (" + cur.getClass().getSimpleName() + ")");
            }
        }
    }

    private static void hookReadableTextAndMonochromeIcons() {
        if (sIsRapido || sIsZomatoGroup) {
            safeHookMethod(Paint.class, "setColor", int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    if (param.thisObject instanceof TextPaint) {
                        int orig = (Integer) param.args[0];
                        int mapped = remapTextColor(orig);
                        if (mapped != orig) param.args[0] = mapped;
                    } else if (sIsRapido) {
                        Paint p = (Paint) param.thisObject;
                        if (p == sBorderPaint || p == sCtaBorderPaint || p == sBlackFillPaint) return;
                        int orig = (Integer) param.args[0];
                        int mapped = remapSurfaceColor(orig, false, false);
                        if (mapped != orig) param.args[0] = mapped;
                    }
                }
            });

            safeHookMethod(Paint.class, "setColor", long.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    long origLong = (Long) param.args[0];
                    if (!Color.isSrgb(origLong)) return;
                    int orig = Color.toArgb(origLong);
                    if (param.thisObject instanceof TextPaint) {
                        int mapped = remapTextColor(orig);
                        if (mapped != orig) param.args[0] = Color.pack(mapped);
                    } else if (sIsRapido) {
                        Paint p = (Paint) param.thisObject;
                        if (p == sBorderPaint || p == sCtaBorderPaint || p == sBlackFillPaint) return;
                        int mapped = remapSurfaceColor(orig, false, false);
                        if (mapped != orig) param.args[0] = Color.pack(mapped);
                    }
                }
            });
        }

        safeHookMethod(TextView.class, "setTextColor", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                int orig = (Integer) param.args[0];
                int mapped = remapTextColor(orig);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(TextView.class, "setTextColor", ColorStateList.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                ColorStateList orig = (ColorStateList) param.args[0];
                ColorStateList mapped = remapTextCsl(orig);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(TextView.class, "setHintTextColor", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                int orig = (Integer) param.args[0];
                int mapped = remapTextColor(orig);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(TextView.class, "setHintTextColor", ColorStateList.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                ColorStateList orig = (ColorStateList) param.args[0];
                ColorStateList mapped = remapTextCsl(orig);
                if (mapped != orig) param.args[0] = mapped;
            }
        });

        safeHookMethod(TextView.class, "onDraw", Canvas.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                TextView tv = (TextView) param.thisObject;
                TextPaint tp = tv.getPaint();
                if (tp != null) {
                    int c = tp.getColor();
                    int m = remapTextColor(c);
                    if (m != c) tp.setColor(m);
                }
                if (!sIsZomatoGroup) {
                    Drawable[] cd = tv.getCompoundDrawablesRelative();
                    if (cd != null) {
                        for (Drawable d : cd) {
                            if (d != null) {
                                Rect b = d.getBounds();
                                liftIconDrawableIfDark(d, b.width(), b.height());
                            }
                        }
                    }
                }
            }
        });

        safeHookMethod(ForegroundColorSpan.class, "updateDrawState", TextPaint.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!active()) return;
                TextPaint ds = (TextPaint) param.args[0];
                if (ds == null) return;
                int c = ds.getColor();
                int m = remapTextColor(c);
                if (m != c) ds.setColor(m);
            }
        });

        if (sIsAmazon) {
            XC_MethodHook amzImgSetHook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!active()) return;
                    ImageView iv = (ImageView) param.thisObject;
                    if (isAmazonMonochromeIcon(iv)) tintAmazonIconDrawable(iv);
                }
            };
            safeHookMethod(ImageView.class, "setImageDrawable", Drawable.class, amzImgSetHook);
            safeHookMethod(ImageView.class, "setImageResource", int.class, amzImgSetHook);
        }

        safeHookMethod(ImageView.class, "onDraw", Canvas.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                ImageView iv = (ImageView) param.thisObject;

                if (sIsFlipkart) {
                    int w = iv.getWidth();
                    int h = iv.getHeight();
                    if (sFkLottieCls != null && sFkLottieCls.isInstance(iv)) {
                        if (isFlipkartHeaderSize(w, h)) {
                            killFlipkartHeaderLottieView(iv, w, h);
                            Canvas c = (Canvas) param.args[0];
                            if (c != null) c.drawRect(0f, 0f, w, h, sBlackFillPaint);
                            param.setResult(null);
                            return;
                        }
                    } else if (isFullWidthBox(w)
                            && h >= Math.round(120f * sDensity)
                            && h <= Math.round(580f * sDensity)) {
                        iv.getLocationOnScreen(sLoc);
                        if (sLoc[1] <= Math.round(50f * sDensity)) {
                            Canvas c = (Canvas) param.args[0];
                            if (c != null) c.drawRect(0f, 0f, w, h, sBlackFillPaint);
                            param.setResult(null);
                            return;
                        }
                    }
                }

                if (sIsAmazon && isAmazonMonochromeIcon(iv)) {
                    tintAmazonIconDrawable(iv);
                    return;
                }

                if (sIsZomatoGroup) return;

                if (iv.getColorFilter() != null) return;
                Drawable d = iv.getDrawable();
                if (d == null) return;
                int w = iv.getWidth() - iv.getPaddingLeft() - iv.getPaddingRight();
                int h = iv.getHeight() - iv.getPaddingTop() - iv.getPaddingBottom();
                liftIconDrawableIfDark(d, w, h);
            }
        });

        XC_MethodHook iconTintHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!active()) return;
                int orig = (Integer) param.args[0];
                int mapped = remapIconColor(orig);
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
    // Layer 4b: Rapido Google Maps (Zero Per-Frame Layer Churn)
    // -------------------------------------------------------------------------
    private static Object getMapStyleOptionsInstance(ClassLoader cl) {
        if (sCachedMapStyleOptions != null) return sCachedMapStyleOptions;
        try {
            Class<?> optCls = XposedHelpers.findClassIfExists(
                    "com.google.android.gms.maps.model.MapStyleOptions", cl);
            if (optCls != null) {
                Constructor<?> ctor = optCls.getConstructor(String.class);
                sCachedMapStyleOptions = ctor.newInstance(OLED_MONO_MAP_JSON);
            }
        } catch (Throwable ignored) {}
        return sCachedMapStyleOptions;
    }

    private static boolean applyDarkFilterToMapTextures(View root) {
        if (root == null) return false;
        if (root instanceof TextureView) {
            if (Boolean.TRUE.equals(sDarkenedTextures.get(root))
                    && root.getLayerType() == View.LAYER_TYPE_HARDWARE) {
                return true;
            }
            try {
                root.setLayerType(View.LAYER_TYPE_HARDWARE, sDarkMapFallbackPaint);
                sDarkenedTextures.put(root, Boolean.TRUE);
                if (sLoggedMap.compareAndSet(false, true)) {
                    XposedBridge.log(TAG + "Rapido map darkened via TextureView GPU filter (" + root.getClass().getName() + ")");
                }
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }
        boolean found = false;
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                if (applyDarkFilterToMapTextures(vg.getChildAt(i))) found = true;
            }
        }
        return found;
    }

    private static void hookRapidoGoogleMaps(ClassLoader cl) {
        final Class<?> gmCls = XposedHelpers.findClassIfExists("com.google.android.gms.maps.GoogleMap", cl);
        final Class<?> optCls = XposedHelpers.findClassIfExists("com.google.android.gms.maps.model.MapStyleOptions", cl);
        final Class<?> gmOptsCls = XposedHelpers.findClassIfExists("com.google.android.gms.maps.GoogleMapOptions", cl);

        if (gmOptsCls != null) {
            safeHookIfDeclared(gmOptsCls, "mapColorScheme", new Class<?>[]{int.class}, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (active()) param.args[0] = 1;
                }
            });
        }

        if (gmCls != null) {
            Method foundStyleMethod = null;
            Method foundSchemeMethod = null;
            try {
                for (Method m : gmCls.getDeclaredMethods()) {
                    Class<?>[] pts = m.getParameterTypes();
                    if (pts.length == 1 && optCls != null && pts[0] == optCls) {
                        foundStyleMethod = m;
                    } else if (pts.length == 1 && pts[0] == int.class && m.getName().toLowerCase().contains("colorscheme")) {
                        foundSchemeMethod = m;
                    }
                }
            } catch (Throwable ignored) {}

            final Method styleMethod = foundStyleMethod;
            final Method schemeMethod = foundSchemeMethod;

            if (styleMethod != null) {
                try {
                    XposedBridge.hookMethod(styleMethod, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (!active()) return;
                            Object darkStyle = getMapStyleOptionsInstance(cl);
                            if (darkStyle != null) {
                                param.args[0] = darkStyle;
                                sNativeMapStyled = true;
                            }
                        }
                    });
                    sHooksOk.incrementAndGet();
                } catch (Throwable ignored) {}
            }

            if (schemeMethod != null) {
                try {
                    XposedBridge.hookMethod(schemeMethod, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (active()) {
                                param.args[0] = 1;
                                sNativeMapStyled = true;
                            }
                        }
                    });
                    sHooksOk.incrementAndGet();
                } catch (Throwable ignored) {}
            }

            try {
                XposedBridge.hookAllConstructors(gmCls, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (!active()) return;
                        Object gm = param.thisObject;
                        boolean applied = false;
                        if (schemeMethod != null) {
                            try {
                                schemeMethod.setAccessible(true);
                                schemeMethod.invoke(gm, 1);
                                applied = true;
                            } catch (Throwable ignored) {}
                        }
                        if (styleMethod != null) {
                            try {
                                Object darkStyle = getMapStyleOptionsInstance(cl);
                                if (darkStyle != null) {
                                    styleMethod.setAccessible(true);
                                    styleMethod.invoke(gm, darkStyle);
                                    applied = true;
                                }
                            } catch (Throwable ignored) {}
                        }
                        if (applied) sNativeMapStyled = true;
                    }
                });
                sHooksOk.incrementAndGet();
            } catch (Throwable ignored) {}
        }

        Class<?> rapidoMapCls = XposedHelpers.findClassIfExists("com.rapido.customermap.map.RapidoMapView", cl);
        if (rapidoMapCls != null) {
            safeHookIfDeclared(rapidoMapCls, "dispatchDraw", new Class<?>[]{Canvas.class}, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!active() || sNativeMapStyled) return;
                    View mv = (View) param.thisObject;
                    if (Boolean.TRUE.equals(sDarkenedMapViews.get(mv))) return;
                    if (applyDarkFilterToMapTextures(mv)) {
                        sDarkenedMapViews.put(mv, Boolean.TRUE);
                    }
                }
            });
            safeHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!active() || sNativeMapStyled) return;
                    if (rapidoMapCls.isInstance(param.thisObject)) {
                        View mv = (View) param.thisObject;
                        sDarkenedMapViews.remove(mv);
                        mv.postDelayed(() -> {
                            if (!sNativeMapStyled && applyDarkFilterToMapTextures(mv)) {
                                sDarkenedMapViews.put(mv, Boolean.TRUE);
                            }
                        }, 600L);
                    }
                }
            });
        }
    }

    // -------------------------------------------------------------------------
    // Layer 5: WebView Engine (No Scroll Thrash, Exact Amazon Hero Removal)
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

    private static boolean isAllowedHost(String url) {
        if (url == null || url.isEmpty() || url.startsWith("about:") || url.startsWith("data:") || url.startsWith("file:")) {
            return true;
        }
        String u = url.toLowerCase();
        int s = u.indexOf("://");
        if (s < 0) return true;
        int start = s + 3;
        int end = u.indexOf('/', start);
        String host = (end < 0) ? u.substring(start) : u.substring(start, end);
        return host.contains("amazon.")
                || host.contains("flipkart.")
                || host.contains("zomato.")
                || host.contains("district.")
                || host.contains("rapido.");
    }

    private static void evalJs(WebView wv, String js) {
        ValueCallback<String> cb = res -> {
            if (res == null || res.contains("els=0") || res.contains("wait:")) return;
            if (sLoggedJs.compareAndSet(false, true)) {
                XposedBridge.log(TAG + "WebView JS -> " + res);
            } else if (!res.contains("hidden=0") && sLoggedHero.compareAndSet(false, true)) {
                XposedBridge.log(TAG + "Amazon hero removed -> " + res);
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
            if (!isAllowedHost(url)) return;
            if (minGapMs > 0 && shouldThrottle(wv, minGapMs)) return;

            attachLiveClients(wv);
            darkenWebViewBacking(wv);
            evalJs(wv, buildShopOledJs());
        } catch (Throwable ignored) {}
    }

    private static void scheduleInject(WebView wv, String hintUrl, String via) {
        if (wv == null || !active()) return;
        if (hintUrl != null && !hintUrl.isEmpty() && (isPaymentOrAuthUrl(hintUrl) || !isAllowedHost(hintUrl))) return;
        try {
            darkenWebViewBacking(wv);
            wv.post(() -> injectShopWeb(wv, hintUrl, via, 0L));
            wv.postDelayed(() -> injectShopWeb(wv, hintUrl, via + "+500", 0L), 500L);
            wv.postDelayed(() -> injectShopWeb(wv, hintUrl, via + "+1800", 0L), 1800L);
            if (sIsAmazon) {
                wv.postDelayed(() -> injectShopWeb(wv, hintUrl, via + "+3800", 0L), 3800L);
            }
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
                    if ((Integer) p.args[1] >= 50) {
                        injectShopWeb((WebView) p.args[0], null, "progress", 600L);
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
                } else if (sIsFlipkart && sFkLottieCls != null && sFkLottieCls.isInstance(param.thisObject)) {
                    watchFlipkartLottieView((View) param.thisObject);
                }
            }
        });

        safeHookMethod(Activity.class, "onWindowFocusChanged", boolean.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (!Boolean.TRUE.equals(param.args[0])) return;
                Activity act = (Activity) param.thisObject;
                if (act == null) return;
                sInPaymentActivity = isPaymentActivity(act.getClass().getName());
                if (!active() || act.getWindow() == null) return;
                applyOledWindowBars(act);
                scanTreeForWebViews(act.getWindow().getDecorView(), "focus");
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
                        injectShopWeb((WebView) param.thisObject, null, "evaljs", 3000L);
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
        String accLight  = hexRgb(sAccentLight);
        String accMid    = hexRgb(sAccentMid);
        String accBorder = hexRgb(sAccentBoxBorder);
        String ctaDark   = hexRgb(CTA_DARK_BG);
        String ctaBorder = hexRgb(CTA_BORDER);
        String amzFlag   = sIsAmazon ? "true" : "false";

        return "(function(){try{"
                + "var rootEl=document.documentElement||document.body;"
                + "if(!rootEl)return 'wait:noroot';"
                + "var isAmz=" + amzFlag + ";"
                + "var isProd=/^\\/(dp|gp\\/product|s)\\b/i.test(location.pathname||'')||!!document.querySelector('#dp,#ppd,#dp-container,.s-main-slot');"
                + "var css='"
                + "html,body,#a-page,#pageContent,#dp,#ppd,.s-main-slot,.a-container,#nav-main,#navbar-main,#nav-subnav,"
                + "#gw-mobile-detail-page,#gwm-Deck,#gwm-Deck-cf,#gwm-Deck-atf,#gwm-Deck-btf,#gwm-window-layout,#gwm-dashboard-container,"
                + "#gw-layout,header,nav,footer,[role=\"main\"],[role=\"banner\"],[role=\"navigation\"]{"
                + "background:#000!important;background-color:#000!important;background-image:none!important;color:#ededed;}"
                + "img,picture,video,canvas,.s-image,.a-dynamic-image,[data-soled-card] *{"
                + "mix-blend-mode:normal!important;background-blend-mode:normal!important;}"
                + "img,picture,video,canvas,.s-image,.a-dynamic-image{"
                + "filter:none!important;-webkit-filter:none!important;opacity:1!important;}"
                + ".s-product-image-container,.a-section.aok-relative img,.a-dynamic-image{border-radius:10px!important;}"
                + ".a-section::after,.a-link-normal::after{background-color:transparent!important;}"
                + "[data-soled-card=\"1\"]{"
                + "background:#0b0b0b!important;background-color:#0b0b0b!important;"
                + "border:1px solid " + accBorder + "!important;border-radius:14px!important;"
                + "box-shadow:none!important;overflow:hidden!important;}"
                + "input,textarea,select{"
                + "background:#141414!important;background-color:#141414!important;color:#f5f5f5!important;"
                + "border:1px solid " + accBorder + "!important;border-radius:10px!important;}"
                + "input::placeholder,textarea::placeholder{color:#9a9a9a!important;}"
                + "a,a span{color:" + accLight + ";}"
                + "[data-soled-cta=\"1\"],[data-soled-cta=\"1\"] *{background-color:" + ctaDark + "!important;color:#f2f2f2!important;border-color:" + ctaBorder + "!important;}"
                + "hr,.a-divider-inner{border-color:#262626!important;background:none!important;}"
                + "';"
                + "if(isAmz){css+='"
                + "#gwm-window-container,#gwm-window,#window-display-backdrop,#wd-backdrop-overscroll,"
                + "#wd-color-image-backdrop,#wd-backdrop-gradient,#WD-carousel-end-arialabel-marker,"
                + "[id^=\"wd-shoppable-\"],[id^=\"wd-strategic-\"],[id^=\"singleVideoCard-\"],"
                + "#gw-mobile-herotator,#gwm-Card-hero,.gwm-Hero,[id*=\"herotator\"],[data-soled-hide-hero=\"1\"]"
                + "{display:none!important;height:0!important;max-height:0!important;min-height:0!important;"
                + "margin:0!important;padding:0!important;overflow:hidden!important;visibility:hidden!important;"
                + "opacity:0!important;background:#000!important;background-image:none!important;}"
                + "#gwm-window-layout{min-height:0!important;padding-top:0!important;margin-top:0!important;}"
                + "#gwm-dashboard-container{margin-top:8px!important;padding-top:4px!important;}';"
                + "if(!isProd){css+='[data-component-type=\"sp-sponsored-result\"],.AdHolder,[cel_widget_id*=\"sp_\"],[id*=\"ape_\"],[data-ad-details]"
                + "{display:none!important;height:0!important;max-height:0!important;min-height:0!important;margin:0!important;padding:0!important;overflow:hidden!important;}';}"
                + "}"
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
                + "function liftMono(c){var y=luma(c),d=sat(c);"
                + "if(d>=38)return y>=110?'" + accLight + "':'" + accMid + "';"
                + "if(y>=145)return null;"
                + "return y<=76?'#f2f2f2':'#b8b8b8';}"
                + "function hideAmzUpperHero(){"
                + "if(!isAmz)return;"
                + "var sel='#gwm-window-container,#gwm-window,#window-display-backdrop,#wd-backdrop-overscroll,#wd-color-image-backdrop,#wd-backdrop-gradient,#WD-carousel-end-arialabel-marker';"
                + "var targets=document.querySelectorAll(sel);"
                + "for(var i=0;i<targets.length;i++){var el=targets[i];if(!el)continue;"
                + "var vids=el.querySelectorAll('video');"
                + "for(var v=0;v<vids.length;v++){try{vids[v].pause();vids[v].removeAttribute('src');}catch(e){}}"
                + "if(!el.hasAttribute('data-soled-hide-hero')){"
                + "el.setAttribute('data-soled-hide-hero','1');"
                + "el.style.setProperty('display','none','important');}}"
                + "var dash=document.getElementById('gwm-dashboard-container');"
                + "if(dash)dash.style.setProperty('margin-top','8px','important');}"
                + "function tagCards(){"
                + "var sel='.s-result-item[data-asin]:not([data-asin=\"\"]),.a-cardui,.a-box,.puis-card-container,"
                + ".s-card-container,#buybox,#corePriceDisplay_desktop_feature_div,.a-carousel-card,[data-id]';"
                + "var cand=document.querySelectorAll(sel),toTag=[];"
                + "for(var i=0;i<cand.length;i++){var el=cand[i];"
                + "if(!el||!el.isConnected||el.hasAttribute('data-soled-card'))continue;"
                + "if(el.closest('[data-soled-card],[data-soled-hide-hero],header,nav,footer,#nav-main'))continue;"
                + "if(el.querySelector('[data-soled-card]'))continue;"
                + "var h=el.offsetHeight,w=el.offsetWidth;"
                + "if(h<44||w<110||h>window.innerHeight*2.4)continue;"
                + "var nested=false;"
                + "for(var j=0;j<toTag.length;j++){if(toTag[j].contains(el)||el.contains(toTag[j])){nested=true;break;}}"
                + "if(!nested)toTag.push(el);}"
                + "for(var k=0;k<toTag.length;k++){toTag[k].setAttribute('data-soled-card','1');}"
                + "}"
                + "function flush(){raf=0;hideAmzUpperHero();tagCards();var nodes=Array.from(q);q.clear();"
                + "var bgW=[],biW=[],fgW=[],bdW=[],ctaW=[],svgW=[];"
                + "for(var i=0;i<nodes.length;i++){var el=nodes[i];if(!el||!el.isConnected||SKIP[el.tagName])continue;"
                + "if(el.closest('[data-soled-hide-hero]'))continue;"
                + "var cs=getComputedStyle(el);"
                + "if(el.tagName==='SVG'||el.tagName==='svg'||el.tagName==='PATH'||el.tagName==='path'){"
                + "var rct=el.getBoundingClientRect();"
                + "if(rct.width>4&&rct.width<=42&&rct.height>4&&rct.height<=42){"
                + "var fl=pRgb(cs.fill);if(fl&&fl[3]>0.2&&(luma(fl)<=105||sat(fl)>=40))svgW.push([el,'fill','#e6e6e6']);"
                + "var sk=pRgb(cs.stroke);if(sk&&sk[3]>0.2&&(luma(sk)<=105||sat(sk)>=40))svgW.push([el,'stroke','#e6e6e6']);}"
                + "continue;}"
                + "var inCard=!!el.closest('[data-soled-card]');"
                + "var isCard=el.hasAttribute('data-soled-card');"
                + "var bg=pRgb(cs.backgroundColor);"
                + "if(bg&&bg[3]>0.18){var y=luma(bg),d=sat(bg);"
                + "if(d>=50&&el.offsetHeight<78){ctaW.push(el);}"
                + "else if(!isCard){"
                + "if(d>=45&&el.offsetHeight>=78){bgW.push([el,'#000']);}"
                + "else if((y>=165&&d<=42)||(y>=160&&d<=130)){"
                + "var hasImg=el.querySelector(':scope>img,:scope>picture');"
                + "bgW.push([el,hasImg?'#121212':(inCard?'transparent':'#000')]);}"
                + "else if(d<=30&&y>4&&y<=80){bgW.push([el,inCard?'transparent':'#000']);}}}"
                + "var bi=cs.backgroundImage;"
                + "if(bi&&bi.indexOf('linear-gradient')>=0&&bi.indexOf('url(')<0){"
                + "biW.push([el,'none']);}"
                + "if(!el.closest('[data-soled-cta]')){"
                + "var fg=pRgb(cs.color);"
                + "if(fg&&fg[3]>0.2){var lf=liftMono(fg);if(lf)fgW.push([el,lf]);}}"
                + "if(!isCard){"
                + "var bw=parseFloat(cs.borderTopWidth)+parseFloat(cs.borderBottomWidth)+parseFloat(cs.borderLeftWidth)+parseFloat(cs.borderRightWidth);"
                + "if(bw>0){var bc=pRgb(cs.borderTopColor)||pRgb(cs.borderBottomColor);"
                + "if(bc&&bc[3]>0.2&&((luma(bc)>=155&&sat(bc)<=38)||sat(bc)>=45)){bdW.push([el,'" + accBorder + "']);}}}}"
                + "for(var z=0;z<ctaW.length;z++){ctaW[z].setAttribute('data-soled-cta','1');}"
                + "for(var b=0;b<bgW.length;b++){bgW[b][0].style.setProperty('background-color',bgW[b][1],'important');}"
                + "for(var c=0;c<biW.length;c++){biW[c][0].style.setProperty('background-image',biW[c][1],'important');}"
                + "for(var d=0;d<fgW.length;d++){fgW[d][0].style.setProperty('color',fgW[d][1],'important');}"
                + "for(var e=0;e<bdW.length;e++){bdW[e][0].style.setProperty('border-color',bdW[e][1],'important');}"
                + "for(var s=0;s<svgW.length;s++){svgW[s][0].style.setProperty(svgW[s][1],svgW[s][2],'important');}}"
                + "window.__sOledRun=function(root){if(!root||root.nodeType!==1)return;q.add(root);"
                + "var ch=root.querySelectorAll('div,section,article,header,nav,footer,main,aside,a,span,p,h1,h2,h3,h4,li,td,th,button,label,strong,b,svg,path');"
                + "for(var i=0;i<ch.length&&i<3500;i++){var c=ch[i];q.add(c);if(c.shadowRoot)window.__sOledRun(c.shadowRoot);}"
                + "if(!raf)raf=requestAnimationFrame(flush);};"
                + "new MutationObserver(function(ms){for(var i=0;i<ms.length;i++){var ad=ms[i].addedNodes;"
                + "for(var j=0;j<ad.length;j++)if(ad[j].nodeType===1)window.__sOledRun(ad[j]);}})"
                + ".observe(rootEl,{childList:true,subtree:true});"
                + "var ticks=0,iv=setInterval(function(){if(document.body)window.__sOledRun(document.body);if(++ticks>=2)clearInterval(iv);},1800);"
                + "}"
                + "window.__sOledRun(document.body||rootEl);"
                + "return 'ok:'+mode+':els='+(document.body?document.body.getElementsByTagName('*').length:0)+':cards='+document.querySelectorAll('[data-soled-card]').length+':hidden='+document.querySelectorAll('[data-soled-hide-hero]').length;"
                + "}catch(e){return 'err:'+e;}})();";
    }
}
