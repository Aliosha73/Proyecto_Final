package co.edu.eam.cards4play.servicios;

import co.edu.eam.cards4play.excepciones.AccesoDenegadoException;
import co.edu.eam.cards4play.excepciones.ConflictoException;
import co.edu.eam.cards4play.excepciones.NoAutenticadoException;
import co.edu.eam.cards4play.excepciones.RecursoNoEncontradoException;
import co.edu.eam.cards4play.modelo.Administrador;
import co.edu.eam.cards4play.modelo.Cliente;
import co.edu.eam.cards4play.modelo.Usuario;
import co.edu.eam.cards4play.repositorio.RepositorioDatos;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

/** Autenticación (Basic Auth), control de roles y registro de clientes. */
public class AuthService {
    private final RepositorioDatos repo;

    public AuthService(RepositorioDatos repo) {
        this.repo = repo;
        crearAdminPorDefecto();
    }

    /** Si no existe ningún administrador, crea uno: usuario "admin" y contraseña "admin123". */
    private void crearAdminPorDefecto() {
        synchronized (repo) {
            if (!repo.hayAdmin()) {
                repo.agregarUsuario(new Administrador("admin", "admin123"));
                repo.guardar();
            }
        }
    }

    /** Recibe el header Authorization ("Basic base64(usuario:contraseña)") y devuelve el usuario. */
    public Usuario autenticar(String cabecera) {
        if (cabecera == null || !cabecera.startsWith("Basic ")) {
            throw new NoAutenticadoException("Debes autenticarte (Basic Auth)");
        }
        String usuario;
        String contrasena;
        try {
            String texto = new String(Base64.getDecoder().decode(cabecera.substring(6).trim()), StandardCharsets.UTF_8);
            int posicion = texto.indexOf(':');
            if (posicion < 0) {
                throw new NoAutenticadoException("Credenciales mal formadas");
            }
            usuario = texto.substring(0, posicion);
            contrasena = texto.substring(posicion + 1);
        } catch (IllegalArgumentException e) {
            throw new NoAutenticadoException("Credenciales mal formadas");
        }
        for (Usuario u : repo.getUsuarios()) {
            if (u.autenticar(usuario, contrasena)) {
                return u;
            }
        }
        throw new NoAutenticadoException("Usuario o contraseña incorrectos");
    }

    public Usuario exigirAdmin(Usuario usuario) {
        if (!usuario.esAdmin()) {
            throw new AccesoDenegadoException("Solo el administrador puede hacer esto");
        }
        return usuario;
    }

    public Cliente exigirCliente(Usuario usuario) {
        if (usuario.esAdmin() || !(usuario instanceof Cliente)) {
            throw new AccesoDenegadoException("Esta acción es solo para clientes");
        }
        return (Cliente) usuario;
    }

    public Cliente registrarCliente(Usuario quien, String nombre, String nombreUsuario, String contrasena) {
        exigirAdmin(quien);
        synchronized (repo) {
            if (repo.buscarUsuarioPorNombre(nombreUsuario).isPresent()) {
                throw new ConflictoException("Ya existe un usuario con el nombre '" + nombreUsuario + "'");
            }
            Cliente cliente = new Cliente(nombre, nombreUsuario, contrasena);
            repo.agregarUsuario(cliente);
            repo.guardar();
            return cliente;
        }
    }

    public List<Cliente> listarClientes(Usuario quien) {
        exigirAdmin(quien);
        return repo.listarClientes();
    }

    public Cliente buscarCliente(String id) {
        return repo.buscarClientePorId(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("El cliente " + id + " no existe"));
    }
}
