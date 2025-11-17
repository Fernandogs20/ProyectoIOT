package com.example.appventure.Utilities;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import com.google.firebase.firestore.GeoPoint;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Resuelve el "área administrativa principal" (estado/provincia/departamento)
 * de forma independiente del país. Fallbacks y cache incluidos.
 */
public class GeoUtils {

    private static final ExecutorService EXEC = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // Cache: clave por lat,lng redondeados + etiqueta de locale
    private static final Map<String, String> CACHE = new HashMap<>();

    private static String key(GeoPoint gp, Locale locale, boolean includeCountry) {
        return String.format(Locale.US, "%.5f,%.5f|%s|%b",
                gp.getLatitude(), gp.getLongitude(),
                locale == null ? "default" : locale.toLanguageTag(),
                includeCountry);
    }

    /**
     * Establece en un TextView el nombre de la región (estado/provincia/departamento)
     * correspondiente al GeoPoint. Usa el locale del dispositivo.
     *
     * @param target         TextView destino
     * @param gp             coordenadas (GeoPoint)
     * @param includeCountry si true, agrega ", {País}" al final si está disponible
     */
    public static void setRegion(TextView target, GeoPoint gp, boolean includeCountry) {
        if (target == null) return;

        if (gp == null) {
            target.setText("Ubicación no definida");
            return;
        }

        // Locale del dispositivo (no forzar país)
        final Locale deviceLocale = target.getResources().getConfiguration().getLocales().get(0);
        final String cacheKey = key(gp, deviceLocale, includeCountry);

        String cached = CACHE.get(cacheKey);
        if (cached != null) {
            target.setText(cached);
            return;
        }

        target.setText("Obteniendo región…");  // placeholder

        final Context appCtx = target.getContext().getApplicationContext();

        EXEC.submit(() -> {
            String resolved = resolveRegion(appCtx, gp, deviceLocale, includeCountry);
            CACHE.put(cacheKey, resolved);
            MAIN.post(() -> target.setText(resolved));
        });
    }

    /**
     * Permite especificar un Locale concreto (por ejemplo, Locale.ENGLISH) si lo prefieres.
     */
    public static void setRegion(TextView target, GeoPoint gp, boolean includeCountry, Locale locale) {
        if (target == null) return;

        if (gp == null) {
            target.setText("Ubicación no definida");
            return;
        }

        final Locale useLocale = (locale != null ? locale : Locale.getDefault());
        final String cacheKey = key(gp, useLocale, includeCountry);

        String cached = CACHE.get(cacheKey);
        if (cached != null) {
            target.setText(cached);
            return;
        }

        target.setText("Obteniendo región…");

        final Context appCtx = target.getContext().getApplicationContext();

        EXEC.submit(() -> {
            String resolved = resolveRegion(appCtx, gp, useLocale, includeCountry);
            CACHE.put(cacheKey, resolved);
            MAIN.post(() -> target.setText(resolved));
        });
    }

    private static String resolveRegion(Context ctx, GeoPoint gp, Locale locale, boolean includeCountry) {
        // Intento 1: locale del usuario
        String name = geocodeAdmin(ctx, gp, locale, includeCountry);
        if (isValid(name)) return name;

        // Intento 2: EN (mejora cobertura cuando el proveedor no soporta bien el locale nativo)
        if (!Locale.ENGLISH.equals(locale)) {
            name = geocodeAdmin(ctx, gp, Locale.ENGLISH, includeCountry);
            if (isValid(name)) return name;
        }

        // Último recurso
        return "Región no disponible";
    }

    private static boolean isValid(String s) {
        return s != null && !s.trim().isEmpty() && !s.startsWith("Error");
    }

    private static String geocodeAdmin(Context ctx, GeoPoint gp, Locale locale, boolean includeCountry) {
        try {
            if (!Geocoder.isPresent()) return "Geocoder no disponible";
            Geocoder geocoder = new Geocoder(ctx, locale);
            List<Address> list = geocoder.getFromLocation(gp.getLatitude(), gp.getLongitude(), 1);
            if (list == null || list.isEmpty()) return "Sin resultados";

            Address a = list.get(0);

            // Cadena de fallbacks (independiente del país)
            // adminArea: estado/provincia/departamento
            String admin = safe(a.getAdminArea());
            String subAdmin = safe(a.getSubAdminArea());   // condado/provincia menor
            String locality = safe(a.getLocality());       // ciudad
            String country = safe(a.getCountryName());

            String base = null;
            if (isValid(admin)) base = admin;
            else if (isValid(subAdmin)) base = subAdmin;
            else if (isValid(locality)) base = locality;
            else base = null;

            if (base == null) return "Región no disponible";

            if (includeCountry && isValid(country)) {
                return base + ", " + country;
            } else {
                return base;
            }
        } catch (IOException e) {
            return "Sin conexión para geocodificar";
        } catch (Exception e) {
            return "Error al geocodificar";
        }
    }

    private static String safe(String s) { return (s == null ? "" : s.trim()); }
}
