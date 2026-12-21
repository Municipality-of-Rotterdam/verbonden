package nl.rotterdam.verbonden.core.features.dossier_mail.application;

import com.samskivert.mustache.Mustache;
import com.samskivert.mustache.MustacheException;
import com.samskivert.mustache.Template;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Een Mustache-e-mailtemplate uit {@code resources/mail-templates}.
 * Een naam die niet in de waarden voorkomt, is een fout in de template of de code en geeft een exception.
 */
final class MailTemplate {

    private static final Mustache.Compiler COMPILER = Mustache.compiler()
            .emptyStringIsFalse(true)
            .nullValue("")
            .strictSections(true)
            .withLoader(MailTemplate::open);

    private final Template template;

    private MailTemplate(Template template) {
        this.template = template;
    }

    static MailTemplate laad(String naam) {
        try (Reader reader = open(naam)) {
            return new MailTemplate(COMPILER.compile(reader));
        } catch (IOException e) {
            throw new IllegalStateException("E-mailtemplate niet te lezen: " + naam, e);
        }
    }

    private static Reader open(String naam) {
        InputStream stream = MailTemplate.class.getResourceAsStream("/mail-templates/" + naam);
        if (stream == null) {
            throw new IllegalArgumentException("E-mailtemplate niet gevonden: " + naam);
        }
        return new InputStreamReader(stream, StandardCharsets.UTF_8);
    }

    String render(Map<String, Object> waarden) {
        try {
            return template.execute(waarden);
        } catch (MustacheException.Context e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }
}
