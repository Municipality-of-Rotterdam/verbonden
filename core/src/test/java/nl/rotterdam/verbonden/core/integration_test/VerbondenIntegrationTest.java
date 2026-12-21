package nl.rotterdam.verbonden.core.integration_test;


import io.zonky.test.db.AutoConfigureEmbeddedDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.lang.annotation.*;

import static io.zonky.test.db.AutoConfigureEmbeddedDatabase.DatabaseProvider.EMBEDDED;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "verbonden.logout.beheer-url=/logout",
        "verbonden.logout.burger-url=/uitloggen",
        "verbonden.mail.wijzigen-url=https://concern.ir.rotterdam.nl/verbonden",
        "verbonden.mail.wijzigen-voorwaarden=U kunt uw keuzes nog 3 dagen gratis aanpassen.",
        "verbonden.mail.getuigen-url=https://concern.ir.rotterdam.nl/verbonden",
        "verbonden.mail.telefoonnummer=14 010",
        "verbonden.mail.antwoord-adres=kcc2@rotterdam.nl"
})
@AutoConfigureEmbeddedDatabase(provider = EMBEDDED)
@Import({InstelbareKlok.Config.class, OpvangendeMailSender.Config.class})

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface VerbondenIntegrationTest {
}
