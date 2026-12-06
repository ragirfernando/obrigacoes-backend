package br.com.player.obrigacoes.shared.config;

import br.com.player.obrigacoes.shared.persistence.Criterios;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Relógio da aplicação no fuso do escritório. Injetável, para que "hoje" seja testável. */
@Configuration
public class RelogioConfig {

    @Bean
    Clock relogio() {
        return Clock.system(Criterios.FUSO);
    }
}
