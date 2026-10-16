package pet_link;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Sobe a aplicação inteira. Nunca usa o banco do .env: sem as variáveis TEST_*, roda num H2 em memória.
 * O CI aponta TEST_DATASOURCE_URL para um Postgres vazio e liga o Flyway, o que confere que as migrações
 * criam exatamente o esquema que as entidades esperam (ddl-auto=validate).
 */
@SpringBootTest(properties = {
        "jwt.expiration=900000",
        "jwt.secret=ci-only-secret-nao-usar-em-producao-9f3a1c8e2b7d4f6a0c5e8d1b",
        "spring.datasource.url=${TEST_DATASOURCE_URL:jdbc:h2:mem:contexto}",
        "spring.datasource.username=${TEST_DATASOURCE_USERNAME:sa}",
        "spring.datasource.password=${TEST_DATASOURCE_PASSWORD:}",
        // Vazios, o driver e o dialeto são deduzidos da URL.
        "spring.datasource.driver-class-name=",
        "spring.jpa.database-platform=",
        "spring.flyway.enabled=${TEST_FLYWAY_ENABLED:false}",
        "spring.jpa.hibernate.ddl-auto=${TEST_DDL_AUTO:create-drop}",
        "STRIPE_SECRET_KEY=",
        "STRIPE_PRICE_ID=",
        "STRIPE_WEBHOOK_SECRET="
})
class PetLinkApplicationTests {

	@Test
	void contextLoads() {
	}

}
