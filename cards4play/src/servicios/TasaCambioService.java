package co.edu.eam.cards4play.servicios;

import co.edu.eam.cards4play.modelo.FuenteTasa;
import co.edu.eam.cards4play.modelo.TasaCambio;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Consulta la tasa USD a COP en una API externa (open.er-api.com, no pide clave).
 * Si la API falla o tarda más del timeout, usa la tasa de la variable de entorno TASA_DEFECTO.
 */
public class TasaCambioService {
    private static final String URL_API = "https://open.er-api.com/v6/latest/USD";
    private static final double TASA_DEFECTO_INICIAL = 4000.0;
    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private final String url;

    public TasaCambioService() {
        this(URL_API);
    }

    /** Permite apuntar a otra URL (útil para pruebas). */
    public TasaCambioService(String url) {
        this.url = url;
    }

    public TasaCambio obtener() {
        try {
            HttpClient cliente = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
            HttpRequest peticion = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(TIMEOUT) // tiempo máximo de espera
                    .GET()
                    .build();
            HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() != 200) {
                throw new IllegalStateException("La API respondió " + respuesta.statusCode());
            }
            JsonObject json = JsonParser.parseString(respuesta.body()).getAsJsonObject();
            double cop = json.getAsJsonObject("rates").get("COP").getAsDouble();
            if (cop <= 0) {
                throw new IllegalStateException("Tasa inválida");
            }
            return new TasaCambio(cop, FuenteTasa.API);

        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            double defecto = leerTasaDefecto();
            System.out.println("La API no respondió, por lo que se toma un valor por defecto de " + defecto);
            return new TasaCambio(defecto, FuenteTasa.DEFECTO);
        }
    }

    /** Lee la variable de entorno TASA_DEFECTO (en el Dockerfile se define con ENV). */
    public static double leerTasaDefecto() {
        String valor = System.getenv("TASA_DEFECTO");
        if (valor == null || valor.isBlank()) {
            return TASA_DEFECTO_INICIAL;
        }
        try {
            double tasa = Double.parseDouble(valor.trim());
            return tasa > 0 ? tasa : TASA_DEFECTO_INICIAL;
        } catch (NumberFormatException e) {
            return TASA_DEFECTO_INICIAL;
        }
    }
}
