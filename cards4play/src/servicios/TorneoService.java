package co.edu.eam.cards4play.servicios;

import co.edu.eam.cards4play.excepciones.RecursoNoEncontradoException;
import co.edu.eam.cards4play.excepciones.SolicitudInvalidaException;
import co.edu.eam.cards4play.modelo.Cliente;
import co.edu.eam.cards4play.modelo.Torneo;
import co.edu.eam.cards4play.modelo.Usuario;
import co.edu.eam.cards4play.repositorio.RepositorioDatos;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** Creación de torneos e inscripción de clientes. */
public class TorneoService {
    private final RepositorioDatos repo;
    private final AuthService auth;

    public TorneoService(RepositorioDatos repo, AuthService auth) {
        this.repo = repo;
        this.auth = auth;
    }

    public Torneo crear(Usuario quien, String nombre, String fechaTexto, int maxParticipantes) {
        auth.exigirAdmin(quien);
        LocalDate fecha;
        try {
            fecha = LocalDate.parse(fechaTexto);
        } catch (DateTimeParseException e) {
            throw new SolicitudInvalidaException("La fecha debe tener el formato yyyy-MM-dd");
        }
        synchronized (repo) {
            Torneo torneo = new Torneo(nombre, fecha, maxParticipantes);
            repo.agregarTorneo(torneo);
            repo.guardar();
            return torneo;
        }
    }

    public List<Torneo> listar() {
        return new ArrayList<>(repo.getTorneos());
    }

    /** Inscribe al cliente: 404 si no existe el torneo, 409 si no hay cupo o ya estaba inscrito. */
    public Torneo inscribir(Usuario quien, String idTorneo) {
        Cliente cliente = auth.exigirCliente(quien);
        synchronized (repo) {
            Torneo torneo = repo.buscarTorneoPorId(idTorneo)
                    .orElseThrow(() -> new RecursoNoEncontradoException("El torneo " + idTorneo + " no existe"));
            cliente.inscribirseTorneo(torneo);
            repo.guardar();
            return torneo;
        }
    }
}
