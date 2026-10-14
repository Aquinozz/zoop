package pet_link;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class PetLinkApplication {

	public static void main(String[] args) {
		// O Docker e o Render rodam em UTC; sem isso o LocalDateTime.now() fica 3 horas adiantado
		// (horário das mensagens e notificações, e agendamentos de hoje recusados como "passados").
		TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
		SpringApplication.run(PetLinkApplication.class, args);
	}

}
