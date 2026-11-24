package co.edu.eam.cards4play.repositorio;

import co.edu.eam.cards4play.modelo.*;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Guarda y carga los datos en un archivo de texto JSON (datos.json).
 * Los objetos del modelo tienen referencias entre sí (una compra apunta a un
 * cliente y a productos), así que en el JSON se guardan solo los IDs y al cargar
 * se vuelven a conectar los objetos.
 */
public class PersistenciaJson {
    private final Path archivo;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public PersistenciaJson(String carpeta) {
        this.archivo = Path.of(carpeta, "datos.json");
        try {
            Files.createDirectories(Path.of(carpeta));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo crear la carpeta de datos", e);
        }
    }

    // ------------------------------------------------ formato del JSON (solo datos simples)

    static class UsuarioDto {
        String id;
        String tipo; // ADMIN o CLIENTE
        String nombre;
        String nombreUsuario;
        String contrasena;
    }

    static class ProductoDto {
        String id;
        String tipo; // CARTA, BOOSTER, SELLADO o ACCESORIO
        String nombre;
        double precioUsd;
        String rareza;             // solo cartas
        List<String> cartaIds;     // solo boosters
        boolean vendido;           // solo boosters
        boolean abierto;           // solo boosters
    }

    static class TorneoDto {
        String id;
        String nombre;
        String fecha;
        int maxParticipantes;
        List<String> participantesIds;
    }

    static class CompraDto {
        String id;
        String clienteId;
        List<String> productoIds;
        List<Double> preciosCop;
        String fecha;
        String fuenteTasa;
    }

    static class DatosDto {
        List<UsuarioDto> usuarios = new ArrayList<>();
        List<ProductoDto> productos = new ArrayList<>();
        List<TorneoDto> torneos = new ArrayList<>();
        List<CompraDto> compras = new ArrayList<>();
    }

    // ------------------------------------------------ guardar

    public synchronized void guardar(RepositorioDatos repo) {
        DatosDto datos = new DatosDto();

        for (Usuario u : repo.getUsuarios()) {
            UsuarioDto dto = new UsuarioDto();
            dto.id = u.getId();
            dto.tipo = u.getRol().name();
            dto.nombreUsuario = u.getNombreUsuario();
            dto.contrasena = u.getContrasena();
            if (u instanceof Cliente c) {
                dto.nombre = c.getNombre();
            }
            datos.usuarios.add(dto);
        }

        for (Producto p : repo.getProductos()) {
            ProductoDto dto = new ProductoDto();
            dto.id = p.getId();
            dto.tipo = p.getTipo();
            dto.nombre = p.getNombre();
            dto.precioUsd = p.getPrecioUsd();
            if (p instanceof Carta c) {
                dto.rareza = c.getRareza().getCodigo();
            }
            if (p instanceof Booster b) {
                dto.cartaIds = new ArrayList<>();
                for (Carta carta : b.getCartasParaGuardar()) {
                    dto.cartaIds.add(carta.getId());
                }
                dto.vendido = b.isVendido();
                dto.abierto = b.isAbierto();
            }
            datos.productos.add(dto);
        }

        for (Torneo t : repo.getTorneos()) {
            TorneoDto dto = new TorneoDto();
            dto.id = t.getId();
            dto.nombre = t.getNombre();
            dto.fecha = t.getFecha().toString();
            dto.maxParticipantes = t.getMaxParticipantes();
            dto.participantesIds = new ArrayList<>();
            for (Cliente c : t.getParticipantes()) {
                dto.participantesIds.add(c.getId());
            }
            datos.torneos.add(dto);
        }

        for (Compra c : repo.getCompras()) {
            CompraDto dto = new CompraDto();
            dto.id = c.getId();
            dto.clienteId = c.getCliente().getId();
            dto.productoIds = new ArrayList<>();
            for (Producto p : c.getProductos()) {
                dto.productoIds.add(p.getId());
            }
            dto.preciosCop = new ArrayList<>(c.getPreciosCop());
            dto.fecha = c.getFecha().toString();
            dto.fuenteTasa = c.getFuenteTasa().name();
            datos.compras.add(dto);
        }

        try {
            // Se escribe primero en un archivo temporal para no dejar el JSON a medias
            Path temporal = archivo.resolveSibling("datos.json.tmp");
            Files.writeString(temporal, gson.toJson(datos), StandardCharsets.UTF_8);
            Files.move(temporal, archivo, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar " + archivo, e);
        }
    }

    // ------------------------------------------------ cargar

    public void cargar(RepositorioDatos repo) {
        if (!Files.exists(archivo)) {
            return; // primera ejecución: no hay datos
        }
        DatosDto datos;
        try {
            datos = gson.fromJson(Files.readString(archivo, StandardCharsets.UTF_8), DatosDto.class);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + archivo, e);
        }
        if (datos == null) {
            return;
        }

        // 1. Usuarios
        Map<String, Cliente> clientes = new HashMap<>();
        if (datos.usuarios != null) {
            for (UsuarioDto dto : datos.usuarios) {
                Usuario usuario;
                if (dto.tipo.equals("CLIENTE")) {
                    Cliente cliente = new Cliente(dto.nombre, dto.nombreUsuario, dto.contrasena);
                    clientes.put(dto.id, cliente);
                    usuario = cliente;
                } else {
                    usuario = new Administrador(dto.nombreUsuario, dto.contrasena);
                }
                usuario.restaurarId(dto.id);
                repo.agregarUsuario(usuario);
            }
        }

        // 2. Productos (primero todo menos boosters, porque los boosters apuntan a cartas)
        Map<String, Producto> productos = new HashMap<>();
        List<ProductoDto> dtoProductos = datos.productos == null ? new ArrayList<>() : datos.productos;
        for (ProductoDto dto : dtoProductos) {
            Producto p = null;
            if (dto.tipo.equals("CARTA")) {
                p = new Carta(dto.nombre, Rareza.desdeCodigo(dto.rareza), dto.precioUsd);
            } else if (dto.tipo.equals("SELLADO")) {
                p = new ProductoSellado(dto.nombre, dto.precioUsd);
            } else if (dto.tipo.equals("ACCESORIO")) {
                p = new Accesorio(dto.nombre, dto.precioUsd);
            }
            if (p != null) {
                p.restaurarId(dto.id);
                productos.put(dto.id, p);
                repo.agregarProducto(p);
            }
        }
        for (ProductoDto dto : dtoProductos) {
            if (dto.tipo.equals("BOOSTER")) {
                Booster b = new Booster(dto.nombre, dto.precioUsd);
                List<Carta> cartas = new ArrayList<>();
                for (String cartaId : dto.cartaIds) {
                    cartas.add((Carta) productos.get(cartaId));
                }
                b.asignarCartas(cartas);
                b.restaurarEstado(dto.vendido, dto.abierto);
                b.restaurarId(dto.id);
                productos.put(dto.id, b);
                repo.agregarProducto(b);
            }
        }

        // 3. Torneos
        if (datos.torneos != null) {
            for (TorneoDto dto : datos.torneos) {
                Torneo t = new Torneo(dto.nombre, LocalDate.parse(dto.fecha), dto.maxParticipantes);
                t.restaurarId(dto.id);
                for (String clienteId : dto.participantesIds) {
                    Cliente c = clientes.get(clienteId);
                    if (c != null) {
                        t.inscribir(c);
                    }
                }
                repo.agregarTorneo(t);
            }
        }

        // 4. Compras (y de ahí se reconstruye el inventario de cada cliente)
        if (datos.compras != null) {
            for (CompraDto dto : datos.compras) {
                Cliente cliente = clientes.get(dto.clienteId);
                if (cliente == null) {
                    continue;
                }
                List<Producto> lista = new ArrayList<>();
                for (String productoId : dto.productoIds) {
                    Producto p = productos.get(productoId);
                    if (p != null) {
                        lista.add(p);
                        cliente.getInventario().agregar(p);
                    }
                }
                repo.agregarCompra(new Compra(dto.id, cliente, lista, dto.preciosCop,
                        LocalDateTime.parse(dto.fecha), FuenteTasa.valueOf(dto.fuenteTasa)));
            }
        }
    }
}
