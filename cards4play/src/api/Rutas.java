package co.edu.eam.cards4play.api;

import co.edu.eam.cards4play.excepciones.ApiException;
import co.edu.eam.cards4play.excepciones.SolicitudInvalidaException;
import co.edu.eam.cards4play.modelo.*;
import co.edu.eam.cards4play.servicios.*;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import spark.Request;
import spark.Response;

import java.util.ArrayList;
import java.util.List;

import static co.edu.eam.cards4play.api.Vistas.mapa;
import static spark.Spark.*;

/** Define todas las rutas (endpoints) de la API REST. */
public class Rutas {
    private static final String JSON = "application/json";

    private final Gson gson = new Gson();
    private final AuthService auth;
    private final InventarioService inventario;
    private final BoosterService boosters;
    private final CompraService compras;
    private final TorneoService torneos;
    private final TasaCambioService tasas;

    public Rutas(AuthService auth, InventarioService inventario, BoosterService boosters,
                 CompraService compras, TorneoService torneos, TasaCambioService tasas) {
        this.auth = auth;
        this.inventario = inventario;
        this.boosters = boosters;
        this.compras = compras;
        this.torneos = torneos;
        this.tasas = tasas;
    }

    public void registrar() {
        before((req, res) -> res.type(JSON));

        get("/", (req, res) -> json(mapa("servicio", "Cards4Play API", "estado", "ok")));

        rutasClientes();
        rutasProductos();
        rutasBoosters();
        rutasCompras();
        rutasTorneos();
        rutasErrores();
    }

    // ============================================================ CLIENTES

    private void rutasClientes() {
        // Solo el ADMIN registra clientes
        post("/clientes", (req, res) -> {
            Usuario admin = admin(req);
            JsonObject datos = cuerpo(req);
            Cliente cliente = auth.registrarCliente(admin, texto(datos, "nombre"),
                    texto(datos, "usuario"), texto(datos, "contrasena"));
            res.status(201);
            return json(Vistas.usuario(cliente));
        });

        get("/clientes", (req, res) -> {
            Usuario admin = admin(req);
            List<Object> lista = new ArrayList<>();
            for (Cliente c : auth.listarClientes(admin)) {
                lista.add(Vistas.usuario(c));
            }
            return json(lista);
        });

        // Historial de compras de un cliente (el admin o el propio cliente)
        get("/clientes/:id/compras", (req, res) -> {
            Usuario quien = usuario(req);
            return json(Vistas.compras(compras.historialDe(quien, req.params(":id"))));
        });
    }

    // ============================================================ CARTAS, SELLADOS, ACCESORIOS

    private void rutasProductos() {
        post("/cartas", (req, res) -> {
            Usuario admin = admin(req);
            JsonObject datos = cuerpo(req);
            TasaCambio tasa = tasas.obtener();
            Carta carta = inventario.crearCarta(admin, texto(datos, "nombre"), texto(datos, "rareza"),
                    numero(datos, "precioUsd"), tasa);
            res.status(201);
            return json(Vistas.producto(carta, tasa));
        });

        get("/cartas", (req, res) -> {
            usuario(req);
            TasaCambio tasa = tasas.obtener();
            return json(Vistas.listaConTasa("cartas", inventario.listarCartas(tasa), tasa));
        });

        post("/sellados", (req, res) -> {
            Usuario admin = admin(req);
            JsonObject datos = cuerpo(req);
            TasaCambio tasa = tasas.obtener();
            ProductoSellado sellado = inventario.crearSellado(admin, texto(datos, "nombre"),
                    numero(datos, "precioUsd"), tasa);
            res.status(201);
            return json(Vistas.producto(sellado, tasa));
        });

        get("/sellados", (req, res) -> {
            usuario(req);
            TasaCambio tasa = tasas.obtener();
            return json(Vistas.listaConTasa("sellados", inventario.listarSellados(tasa), tasa));
        });

        post("/accesorios", (req, res) -> {
            Usuario admin = admin(req);
            JsonObject datos = cuerpo(req);
            TasaCambio tasa = tasas.obtener();
            Accesorio accesorio = inventario.crearAccesorio(admin, texto(datos, "nombre"),
                    numero(datos, "precioUsd"), tasa);
            res.status(201);
            return json(Vistas.producto(accesorio, tasa));
        });

        get("/accesorios", (req, res) -> {
            usuario(req);
            TasaCambio tasa = tasas.obtener();
            return json(Vistas.listaConTasa("accesorios", inventario.listarAccesorios(tasa), tasa));
        });

        // Cambiar nombre y precio de cualquier producto
        put("/productos/:id", (req, res) -> {
            Usuario admin = admin(req);
            JsonObject datos = cuerpo(req);
            TasaCambio tasa = tasas.obtener();
            Producto producto = inventario.actualizar(admin, req.params(":id"), texto(datos, "nombre"),
                    numero(datos, "precioUsd"), tasa);
            return json(Vistas.producto(producto, tasa));
        });
    }

    // ============================================================ BOOSTERS

    private void rutasBoosters() {
        // Solo el ADMIN crea boosters; el sistema les asigna las 10 cartas
        post("/boosters", (req, res) -> {
            Usuario admin = admin(req);
            JsonObject datos = cuerpo(req);
            TasaCambio tasa = tasas.obtener();
            Booster booster = boosters.crear(admin, texto(datos, "nombre"), numero(datos, "precioUsd"), tasa);
            res.status(201);
            return json(Vistas.producto(booster, tasa)); // no muestra las cartas
        });

        // Boosters disponibles para la venta (sin mostrar las cartas)
        get("/boosters", (req, res) -> {
            usuario(req);
            TasaCambio tasa = tasas.obtener();
            return json(Vistas.listaConTasa("boosters", boosters.listarDisponibles(tasa), tasa));
        });

        post("/boosters/:id/abrir", (req, res) -> {
            Usuario cliente = cliente(req);
            String id = req.params(":id");
            List<Carta> cartas = boosters.abrir(cliente, id);
            return json(mapa("boosterId", id, "cartas", Vistas.productos(cartas, null)));
        });
    }

    // ============================================================ COMPRAS E INVENTARIO DEL CLIENTE

    private void rutasCompras() {
        // Cuerpo: {"productoIds": ["id1", "id2"]}
        post("/compras", (req, res) -> {
            Usuario cliente = cliente(req);
            List<String> ids = listaTextos(cuerpo(req), "productoIds");
            TasaCambio tasa = tasas.obtener();
            Compra compra = compras.comprar(cliente, ids, tasa);
            res.status(201);
            return json(Vistas.compra(compra));
        });

        // Historial del cliente que hace la petición
        get("/compras/mias", (req, res) -> {
            Usuario cliente = cliente(req);
            return json(Vistas.compras(compras.historialPropio(cliente)));
        });

        // Lo que el cliente tiene (los boosters sin abrir no muestran su contenido)
        get("/inventario/mio", (req, res) -> {
            Cliente cliente = (Cliente) cliente(req);
            return json(Vistas.productos(cliente.verInventario(), null));
        });
    }

    // ============================================================ TORNEOS

    private void rutasTorneos() {
        post("/torneos", (req, res) -> {
            Usuario admin = admin(req);
            JsonObject datos = cuerpo(req);
            Torneo torneo = torneos.crear(admin, texto(datos, "nombre"), texto(datos, "fecha"),
                    entero(datos, "maxParticipantes"));
            res.status(201);
            return json(Vistas.torneo(torneo));
        });

        get("/torneos", (req, res) -> {
            usuario(req);
            List<Object> lista = new ArrayList<>();
            for (Torneo t : torneos.listar()) {
                lista.add(Vistas.torneo(t));
            }
            return json(lista);
        });

        post("/torneos/:id/inscripcion", (req, res) -> {
            Usuario cliente = cliente(req);
            Torneo torneo = torneos.inscribir(cliente, req.params(":id"));
            res.status(201);
            return json(Vistas.torneo(torneo));
        });
    }

    // ============================================================ ERRORES

    private void rutasErrores() {
        // Errores de negocio: cada uno trae su código HTTP (400, 401, 403, 404, 409)
        exception(ApiException.class, (e, req, res) -> responderError(res, e.getCodigoHttp(), e.getMessage()));
        // Cualquier otro error inesperado
        exception(Exception.class, (e, req, res) -> {
            e.printStackTrace();
            responderError(res, 500, "Error interno del servidor");
        });
        // Ruta que no existe
        notFound((req, res) -> {
            res.type(JSON);
            return json(mapa("error", "Ruta no encontrada"));
        });
    }

    private void responderError(Response res, int codigo, String mensaje) {
        res.status(codigo);
        res.type(JSON);
        res.body(json(mapa("error", mensaje)));
    }

    // ============================================================ AUTENTICACIÓN

    private Usuario usuario(Request req) {
        return auth.autenticar(req.headers("Authorization"));
    }

    private Usuario admin(Request req) {
        return auth.exigirAdmin(usuario(req));
    }

    private Usuario cliente(Request req) {
        return auth.exigirCliente(usuario(req));
    }

    // ============================================================ LEER LA PETICIÓN

    private String json(Object objeto) {
        return gson.toJson(objeto);
    }

    private JsonObject cuerpo(Request req) {
        try {
            JsonElement elemento = JsonParser.parseString(req.body());
            if (!elemento.isJsonObject()) {
                throw new SolicitudInvalidaException("El cuerpo debe ser un objeto JSON");
            }
            return elemento.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new SolicitudInvalidaException("JSON inválido");
        }
    }

    private String texto(JsonObject datos, String campo) {
        JsonElement e = datos.get(campo);
        if (e == null || !e.isJsonPrimitive() || e.getAsString().isBlank()) {
            throw new SolicitudInvalidaException("El campo '" + campo + "' es obligatorio");
        }
        return e.getAsString().trim();
    }

    private double numero(JsonObject datos, String campo) {
        JsonElement e = datos.get(campo);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            throw new SolicitudInvalidaException("El campo '" + campo + "' es obligatorio y debe ser un número");
        }
        return e.getAsDouble();
    }

    private int entero(JsonObject datos, String campo) {
        double valor = numero(datos, campo);
        if (valor != Math.floor(valor)) {
            throw new SolicitudInvalidaException("El campo '" + campo + "' debe ser un número entero");
        }
        return (int) valor;
    }

    private List<String> listaTextos(JsonObject datos, String campo) {
        JsonElement e = datos.get(campo);
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() == 0) {
            throw new SolicitudInvalidaException("El campo '" + campo + "' debe ser una lista con al menos un id");
        }
        List<String> lista = new ArrayList<>();
        JsonArray arreglo = e.getAsJsonArray();
        for (JsonElement item : arreglo) {
            if (!item.isJsonPrimitive() || item.getAsString().isBlank()) {
                throw new SolicitudInvalidaException("El campo '" + campo + "' solo puede tener ids de texto");
            }
            lista.add(item.getAsString().trim());
        }
        return lista;
    }
}
