package br.com.player.obrigacoes;

import org.springframework.boot.SpringApplication;

/**
 * Sobe a aplicação em dev com um MySQL descartável via Testcontainers (sem precisar do Docker Compose).
 */
public class TestObrigacoesBackendApplication {

    public static void main(String[] args) {
        SpringApplication.from(ObrigacoesBackendApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }

}
