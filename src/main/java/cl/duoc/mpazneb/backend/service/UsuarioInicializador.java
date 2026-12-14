package cl.duoc.mpazneb.backend.service;

import cl.duoc.mpazneb.backend.repository.UsuarioRepositorio;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class UsuarioInicializador implements ApplicationRunner {

    private final UsuarioRepositorio repositorio;

    public UsuarioInicializador(UsuarioRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public void run(ApplicationArguments args) {
        crearSiNoExiste("utp.demo", "Utp2026", "ADMIN");
        crearSiNoExiste("asistente.aula2", "Aula2026", "ASISTENTE");
    }

    private void crearSiNoExiste(
        String alias,
        String clave,
        String rol
    ) {
        if (repositorio.existeAlias(alias)) {
            return;
        }

        String sal = SeguridadUsuario.nuevaSal();
        String hash = SeguridadUsuario.sha256(clave, sal);

        repositorio.crear(alias, rol, hash, sal);

        System.out.println("Cuenta inicial creada: " + alias);
    }
}