package com.example.appventure.Guia.adapters;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appventure.R;
import com.example.appventure.models.Tour;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.JointType;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.firebase.firestore.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DetalleTourAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int COLOR_BRAND = 0xFF006970;

    public interface OnDetalleListener {
        void onChatClick();
        void onQRClick();
        void onMapClick();
        void onVerTodoClick();
    }

    public static final int TYPE_INFO = 0;
    public static final int TYPE_MAP = 1;
    public static final int TYPE_RESUMEN = 2;
    public static final int TYPE_RECORRIDO = 3;

    private final List<Integer> viewTypes;
    private final OnDetalleListener listener;
    private final Tour tour;

    public DetalleTourAdapter(List<Integer> viewTypes,
                              OnDetalleListener listener,
                              Tour tour) {
        this.viewTypes = viewTypes;
        this.listener = listener;
        this.tour = tour;
    }

    @Override
    public int getItemViewType(int position) {
        return viewTypes.get(position);
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_INFO) {
            return new InfoVH(inflater.inflate(R.layout.item_detalle_info, parent, false));
        } else if (viewType == TYPE_MAP) {
            return new MapVH(inflater.inflate(R.layout.item_detalle_map, parent, false));
        } else if (viewType == TYPE_RECORRIDO) {
            return new RecorridoVH(inflater.inflate(R.layout.item_detalle_recorrido, parent, false));
        } else {
            return new ResumenVH(inflater.inflate(R.layout.item_detalle_resumen, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        int type = getItemViewType(position);
        if (type == TYPE_INFO) {
            InfoVH vh = (InfoVH) holder;
            
            // Nombre del tour
            vh.txtTourName.setText(tour.getTitulo() != null ? tour.getTitulo() : "Sin título");
            
            // Fecha
            String fechaStr = "Sin fecha";
            if (tour.getFechaInicio() != null) {
                try {
                    Date date = tour.getFechaInicio();
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault());
                    sdf.setTimeZone(java.util.TimeZone.getTimeZone("America/Lima"));
                    fechaStr = sdf.format(date);
                } catch (Exception e) {
                    fechaStr = "Fecha no disponible";
                }
            }
            vh.txtFecha.setText(fechaStr);
            
            // Ubicación - Usar Geocoder para obtener nombre del lugar (PUNTO FINAL - última ubicación)
            if (tour.getUbicaciones() != null && !tour.getUbicaciones().isEmpty()) {
                // Obtener la ÚLTIMA ubicación (punto final del recorrido)
                int ultimoIndice = tour.getUbicaciones().size() - 1;
                GeoPoint geoPoint = tour.getUbicaciones().get(ultimoIndice);
                obtenerNombreLugar(geoPoint.getLatitude(), geoPoint.getLongitude(), vh.txtUbicacion);
            } else {
                vh.txtUbicacion.setText("Sin ubicación");
            }
            
            // Estado
            String estado = tour.getEstado() != null ? formatEstado(tour.getEstado()) : "Sin estado";
            vh.txtEstado.setText(estado);
            vh.txtEstado.setTextColor(getEstadoColor(vh.itemView, tour.getEstado()));
            
            vh.btnChatTour.setOnClickListener(v -> listener.onChatClick());
            vh.btnScanQR.setOnClickListener(v -> listener.onQRClick());
            
        } else if (type == TYPE_MAP) {
            MapVH vh = (MapVH) holder;
            vh.mapPreview.setOnClickListener(v -> listener.onMapClick());
            
        } else if (type == TYPE_RECORRIDO) {
            RecorridoVH vh = (RecorridoVH) holder;
            
            // Debug: verificar ubicaciones
            Log.d("DetalleTourAdapter", "Tour: " + tour.getTitulo());
            Log.d("DetalleTourAdapter", "Ubicaciones: " + (tour.getUbicaciones() != null ? tour.getUbicaciones().size() : "null"));
            
            // Inicializar MapView
            vh.mapView.onCreate(null);
            vh.mapView.onResume();
            
            // Configurar mapa cuando esté listo
            vh.mapView.getMapAsync(googleMap -> {
                googleMap.getUiSettings().setMapToolbarEnabled(false);
                googleMap.getUiSettings().setZoomControlsEnabled(true);
                
                if (tour.getUbicaciones() != null && !tour.getUbicaciones().isEmpty()) {
                    Log.d("DetalleTourAdapter", "Dibujando " + tour.getUbicaciones().size() + " ubicaciones");
                    List<LatLng> routePoints = new ArrayList<>();
                    for (GeoPoint gp : tour.getUbicaciones()) {
                        if (gp != null) {
                            routePoints.add(new LatLng(gp.getLatitude(), gp.getLongitude()));
                        }
                    }
                    
                    if (!routePoints.isEmpty()) {
                        // Dibujar polyline
                        PolylineOptions polyline = new PolylineOptions()
                                .addAll(routePoints)
                                .width(10f)
                                .geodesic(true)
                                .color(COLOR_BRAND)
                                .jointType(JointType.ROUND);
                        googleMap.addPolyline(polyline);
                        
                        // Agregar marcadores numerados
                        for (int i = 0; i < routePoints.size(); i++) {
                            LatLng point = routePoints.get(i);
                            String title = (i == 0) ? "Inicio" : 
                                          (i == routePoints.size() - 1) ? "Fin" : 
                                          "Parada " + (i + 1);
                            googleMap.addMarker(new MarkerOptions()
                                    .position(point)
                                    .title(title)
                                    .icon(createNumberedMarker(vh.itemView, i + 1)));
                        }
                        
                        // Ajustar cámara para mostrar toda la ruta
                        LatLngBounds.Builder builder = LatLngBounds.builder();
                        for (LatLng point : routePoints) {
                            builder.include(point);
                        }
                        int padding = (int) (vh.itemView.getResources().getDisplayMetrics().widthPixels * 0.16f);
                        googleMap.moveCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), padding));
                    }
                }
            });
            
            // Botón Ver en el mapa
            vh.btnVerEnMapa.setOnClickListener(v -> {
                if (tour.getUbicaciones() != null && !tour.getUbicaciones().isEmpty()) {
                    abrirGoogleMapsConRuta(vh.itemView, tour.getUbicaciones(), tour.getTitulo());
                }
            });
            
        } else if (type == TYPE_RESUMEN) {
            ResumenVH vh = (ResumenVH) holder;
            
            // Mostrar valores básicos del resumen
            int totalClientes = tour.getCapacidadActual() != null ? tour.getCapacidadActual().intValue() : 0;
            vh.tvTotalClientes.setText(String.valueOf(totalClientes));
            vh.tvCheckInRealizados.setText("0");
            vh.tvPendientes.setText(String.valueOf(totalClientes));
            
            // Botón Ver todo
            vh.btnVerTodo.setOnClickListener(v -> listener.onVerTodoClick());
        }
    }

    private String formatEstado(String estado) {
        if (estado == null) return "Sin estado";
        switch (estado) {
            case "publicado":
                return "Próximo";
            case "en_curso":
                return "En Curso";
            case "finalizado":
                return "Finalizado";
            default:
                return estado;
        }
    }

    private int getEstadoColor(View view, String estado) {
        if (estado == null) return view.getContext().getColor(android.R.color.black);
        switch (estado) {
            case "publicado":
                return view.getContext().getColor(android.R.color.holo_green_dark);
            case "en_curso":
                return view.getContext().getColor(android.R.color.holo_orange_dark);
            case "finalizado":
                return view.getContext().getColor(android.R.color.darker_gray);
            default:
                return view.getContext().getColor(android.R.color.black);
        }
    }

    /**
     * Abre Google Maps con la ruta completa
     */
    private void abrirGoogleMapsConRuta(View view, List<GeoPoint> ubicaciones, String titulo) {
        // Log para debug
        android.util.Log.d("DetalleTourAdapter", "Abriendo mapa para: " + titulo);
        if (ubicaciones != null) {
            for (int i = 0; i < ubicaciones.size(); i++) {
                GeoPoint gp = ubicaciones.get(i);
                android.util.Log.d("DetalleTourAdapter", "Ubicación " + i + ": " + gp.getLatitude() + ", " + gp.getLongitude());
            }
        }
        
        if (ubicaciones == null || ubicaciones.size() < 2) {
            // Si solo hay un punto, abre ubicación simple
            if (ubicaciones != null && ubicaciones.size() == 1) {
                GeoPoint punto = ubicaciones.get(0);
                Uri geoUri = Uri.parse("geo:" + punto.getLatitude() + "," + punto.getLongitude() 
                        + "?q=" + punto.getLatitude() + "," + punto.getLongitude() 
                        + "(" + Uri.encode(titulo != null ? titulo : "Tour") + ")");
                Intent mapIntent = new Intent(Intent.ACTION_VIEW, geoUri);
                mapIntent.setPackage("com.google.android.apps.maps");
                view.getContext().startActivity(mapIntent);
            }
            return;
        }

        // Construir URL para ruta con múltiples puntos
        GeoPoint origen = ubicaciones.get(0);
        GeoPoint destino = ubicaciones.get(ubicaciones.size() - 1);

        StringBuilder uri = new StringBuilder("https://www.google.com/maps/dir/?api=1");
        uri.append("&origin=").append(origen.getLatitude()).append(",").append(origen.getLongitude());
        uri.append("&destination=").append(destino.getLatitude()).append(",").append(destino.getLongitude());

        // Waypoints intermedios (máximo 20)
        if (ubicaciones.size() > 2) {
            uri.append("&waypoints=");
            int limit = Math.min(ubicaciones.size() - 2, 20);
            for (int i = 1; i <= limit; i++) {
                GeoPoint waypoint = ubicaciones.get(i);
                uri.append(waypoint.getLatitude()).append(",").append(waypoint.getLongitude());
                if (i < limit) uri.append("|");
            }
        }

        // Modo de viaje
        uri.append("&travelmode=walking");

        Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString()));
        mapIntent.setPackage("com.google.android.apps.maps");
        view.getContext().startActivity(mapIntent);
    }

    /**
     * Crea un marcador circular con número
     */
    private BitmapDescriptor createNumberedMarker(View view, int number) {
        float scale = view.getResources().getDisplayMetrics().density;
        int size = (int)(32 * scale);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);

        // Círculo de fondo
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setColor(COLOR_BRAND);
        canvas.drawCircle(size/2f, size/2f, size/2f, paint);

        // Texto del número
        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(android.graphics.Paint.Align.CENTER);
        paint.setTextSize(14 * scale);
        android.graphics.Rect rect = new android.graphics.Rect();
        String text = String.valueOf(number);
        paint.getTextBounds(text, 0, text.length(), rect);
        float y = size/2f - rect.exactCenterY();
        canvas.drawText(text, size/2f, y, paint);

        return BitmapDescriptorFactory.fromBitmap(bmp);
    }

    @Override
    public int getItemCount() {
        return viewTypes.size();
    }

    static class InfoVH extends RecyclerView.ViewHolder {
        TextView txtTourName, txtFecha, txtUbicacion, txtEstado;
        Button btnChatTour, btnScanQR;

        InfoVH(View v) {
            super(v);
            txtTourName  = v.findViewById(R.id.txtTourName);
            txtFecha     = v.findViewById(R.id.txtFechaTour);
            txtUbicacion = v.findViewById(R.id.txtUbicacionTour);
            txtEstado    = v.findViewById(R.id.txtEstadoTour);
            btnChatTour  = v.findViewById(R.id.btnChatTour);
            btnScanQR    = v.findViewById(R.id.btnScanQR);
        }
    }

    static class MapVH extends RecyclerView.ViewHolder {
        ImageView mapPreview;
        MapVH(View v) { 
            super(v); 
            mapPreview = v.findViewById(R.id.mapPreview); 
        }
    }

    static class RecorridoVH extends RecyclerView.ViewHolder {
        MapView mapView;
        TextView btnVerEnMapa;
        
        RecorridoVH(View v) { 
            super(v);
            mapView = v.findViewById(R.id.mapViewRecorrido);
            btnVerEnMapa = v.findViewById(R.id.btnVerEnMapa);
        }
    }

    static class ResumenVH extends RecyclerView.ViewHolder {
        TextView tvTotalClientes, tvCheckInRealizados, tvPendientes, btnVerTodo;
        
        ResumenVH(View v) { 
            super(v);
            tvTotalClientes = v.findViewById(R.id.tvTotalClientes);
            tvCheckInRealizados = v.findViewById(R.id.tvCheckInRealizados);
            tvPendientes = v.findViewById(R.id.tvPendientes);
            btnVerTodo = v.findViewById(R.id.btnVerTodo);
        }
    }
    
    // Método para obtener el nombre del lugar usando Geocoder
    private void obtenerNombreLugar(double lat, double lng, TextView textView) {
        // Mostrar "Buscando..." temporalmente
        textView.setText("Buscando ubicación...");
        
        // Ejecutar Geocoder en un thread separado
        new Thread(() -> {
            try {
                // Verificar que Geocoder está disponible
                if (!android.location.Geocoder.isPresent()) {
                    android.util.Log.w("DetalleTourAdapter", "Geocoder no está disponible");
                    textView.post(() -> textView.setText(String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng)));
                    return;
                }
                
                android.location.Geocoder geocoder = new android.location.Geocoder(textView.getContext(), Locale.getDefault());
                java.util.List<android.location.Address> addresses = geocoder.getFromLocation(lat, lng, 5);
                
                if (addresses != null && !addresses.isEmpty()) {
                    android.location.Address address = addresses.get(0);
                    
                    android.util.Log.d("DetalleTourAdapter", "=== Geocoder para (" + lat + ", " + lng + ") ===");
                    android.util.Log.d("DetalleTourAdapter", "  Locality: " + address.getLocality());
                    android.util.Log.d("DetalleTourAdapter", "  SubAdminArea: " + address.getSubAdminArea());
                    android.util.Log.d("DetalleTourAdapter", "  AdminArea: " + address.getAdminArea());
                    
                    // Construir el nombre del lugar
                    StringBuilder resultado = new StringBuilder();
                    boolean encontrado = false;
                    
                    // Prioridad 1: Locality (ciudad/distrito)
                    if (address.getLocality() != null 
                            && !address.getLocality().equalsIgnoreCase("Perú")
                            && !address.getLocality().equalsIgnoreCase("Peru")) {
                        resultado.append(address.getLocality());
                        encontrado = true;
                    }
                    
                    // Prioridad 2: SubAdminArea (provincia) si no tenemos Locality
                    if (!encontrado && address.getSubAdminArea() != null 
                            && !address.getSubAdminArea().equalsIgnoreCase("Perú")
                            && !address.getSubAdminArea().equalsIgnoreCase("Peru")) {
                        resultado.append(address.getSubAdminArea());
                        encontrado = true;
                    }
                    
                    // Prioridad 3: SubLocality
                    if (!encontrado && address.getSubLocality() != null 
                            && !address.getSubLocality().equalsIgnoreCase("Perú")
                            && !address.getSubLocality().equalsIgnoreCase("Peru")) {
                        resultado.append(address.getSubLocality());
                        encontrado = true;
                    }
                    
                    // Prioridad 4: FeatureName
                    if (!encontrado && address.getFeatureName() != null 
                            && !address.getFeatureName().equalsIgnoreCase("Perú")
                            && !address.getFeatureName().equalsIgnoreCase("Peru")
                            && !address.getFeatureName().matches("^-?\\d+(\\.\\d+)?$")) {
                        resultado.append(address.getFeatureName());
                        encontrado = true;
                    }
                    
                    // Agregar AdminArea (departamento) si es diferente
                    if (address.getAdminArea() != null 
                            && !address.getAdminArea().equalsIgnoreCase("Perú")
                            && !address.getAdminArea().equalsIgnoreCase("Peru")
                            && (resultado.length() == 0 || !resultado.toString().contains(address.getAdminArea()))) {
                        if (resultado.length() > 0) resultado.append(", ");
                        resultado.append(address.getAdminArea());
                    }
                    
                    String resultadoFinal;
                    if (resultado.length() == 0 || resultado.toString().trim().equalsIgnoreCase("Perú")) {
                        resultadoFinal = String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng);
                    } else {
                        resultadoFinal = resultado.toString();
                    }
                    
                    // Actualizar UI en el thread principal
                    final String nombreFinal = resultadoFinal;
                    textView.post(() -> textView.setText(nombreFinal));
                } else {
                    android.util.Log.w("DetalleTourAdapter", "Geocoder no encontró direcciones");
                    textView.post(() -> textView.setText(String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng)));
                }
            } catch (Exception e) {
                android.util.Log.e("DetalleTourAdapter", "Error al obtener nombre del lugar", e);
                textView.post(() -> textView.setText(String.format(Locale.getDefault(), "%.5f, %.5f", lat, lng)));
            }
        }).start();
    }
    
}
