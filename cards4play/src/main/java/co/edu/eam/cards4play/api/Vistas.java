package co.edu.eam.cards4play.api;

import co.edu.eam.cards4play.modelo.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Convierte los objetos del modelo en mapas para devolverlos como JSON.
 * Así se controla qué se muestra: nunca la contraseña, y las cartas de un
 * booster solo si ya fue abierto.
 */
public class Vistas {

    /** Crea un mapa a partir de pares clave, valor, clave, valor... */
    public static Map<String, Object> mapa(Object... clavesValores) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < clavesValores.length; i += 2) {
            m.put((String) clavesValores[i], clavesValores[i + 1]);
        }
        return m;
    }

    public static Map<String, Object> usuario(Usuario u) {
        Map<String, Object> m = mapa("id", u.getId(), "usuario", u.getNombreUsuario(), "rol", u.getRol());
        if (u instanceof Cliente c) {
            m.put("nombre", c.getNombre());
        }
        return m;
    }

    /** Si tasa es null no se muestra el precio en COP. */
    public static Map<String, Object> producto(Producto p, TasaCambio tasa) {
        Map<String, Object> m = mapa("id", p.getId(), "tipo", p.getTipo(), "nombre", p.getNombre(),
                "precioUsd", p.getPrecioUsd());
        if (tasa != null) {
            m.put("precioCop", p.getPrecioCop());
            m.put("fuenteTasa", tasa.getFuente());
        }
        if (p instanceof Carta c) {
            m.put("rareza", c.getRareza().getCodigo());
        }
        if (p instanceof Booster b) {
            m.put("abierto", b.isAbierto());
            if (b.isAbierto()) { // las cartas solo se ven si ya fue abierto
                m.put("cartas", productos(b.getCartasVisibles(), null));
            }
        }
        return m;
    }

    public static List<Map<String, Object>> productos(List<? extends Producto> lista, TasaCambio tasa) {
        List<Map<String, Object>> resultado = new ArrayList<>();
        for (Producto p : lista) {
            resultado.add(producto(p, tasa));
        }
        return resultado;
    }

    /** Respuesta de una lista de productos: incluye la tasa usada y su origen (API o DEFECTO). */
    public static Map<String, Object> listaConTasa(String clave, List<? extends Producto> lista, TasaCambio tasa) {
        return mapa("tasaUsdCop", tasa.getValor(), "fuenteTasa", tasa.getFuente(), clave, productos(lista, tasa));
    }

    public static Map<String, Object> torneo(Torneo t) {
        List<Map<String, Object>> participantes = new ArrayList<>();
        for (Cliente c : t.getParticipantes()) {
            participantes.add(mapa("id", c.getId(), "nombre", c.getNombre()));
        }
        return mapa("id", t.getId(), "nombre", t.getNombre(), "fecha", t.getFecha().toString(),
                "maxParticipantes", t.getMaxParticipantes(), "inscritos", t.getParticipantes().size(),
                "cuposDisponibles", t.getCuposDisponibles(), "participantes", participantes);
    }

    /** En una compra, los boosters abiertos muestran sus cartas y los cerrados no detallan su contenido. */
    public static Map<String, Object> compra(Compra c) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 0; i < c.getProductos().size(); i++) {
            Map<String, Object> item = producto(c.getProductos().get(i), null);
            item.put("precioCop", c.getPreciosCop().get(i)); // el precio que se pagó en ese momento
            items.add(item);
        }
        return mapa("id", c.getId(), "fecha", c.getFecha().toString(), "total", c.getTotal(),
                "fuenteTasa", c.getFuenteTasa(), "productos", items);
    }

    public static List<Map<String, Object>> compras(List<Compra> lista) {
        List<Map<String, Object>> resultado = new ArrayList<>();
        for (Compra c : lista) {
            resultado.add(compra(c));
        }
        return resultado;
    }
}
