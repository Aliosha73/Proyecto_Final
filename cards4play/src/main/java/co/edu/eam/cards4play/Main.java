package co.edu.eam.cards4play;

import co.edu.eam.cards4play.api.Rutas;
import co.edu.eam.cards4play.repositorio.PersistenciaJson;
import co.edu.eam.cards4play.repositorio.RepositorioDatos;
import co.edu.eam.cards4play.servicios.*;

import static spark.Spark.port;


public class Main {

    public static void main(String[] args) {
        // Configuración (se puede cambiar con variables de entorno)
        int puerto = 4567;
        if (System.getenv("PORT") != null) {
            puerto = Integer.parseInt(System.getenv("PORT"));
        }
        String carpetaDatos = "data";
        if (System.getenv("DATA_DIR") != null) {
            carpetaDatos = System.getenv("DATA_DIR");
        }

        // Repositorio (carga los datos guardados) y servicios
        RepositorioDatos repo = new RepositorioDatos(new PersistenciaJson(carpetaDatos));
        AuthService auth = new AuthService(repo);
        InventarioService inventario = new InventarioService(repo, auth);
        BoosterService boosters = new BoosterService(repo, auth);
        CompraService compras = new CompraService(repo, auth);
        TorneoService torneos = new TorneoService(repo, auth);
        TasaCambioService tasas = new TasaCambioService();

        // Rutas de la API
        port(puerto);
        new Rutas(auth, inventario, boosters, compras, torneos, tasas).registrar();

        System.out.println("Cards4Play corriendo en el puerto " + puerto + " | datos en: " + carpetaDatos
                + " | tasa por defecto: " + TasaCambioService.leerTasaDefecto());
    }
}
