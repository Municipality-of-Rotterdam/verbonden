package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.identity.Roles;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeResource;
import org.apache.wicket.injection.Injector;
import org.apache.wicket.request.resource.AbstractResource;
import org.apache.wicket.request.resource.ContentDisposition;
import org.apache.wicket.request.resource.IResource;
import org.apache.wicket.request.resource.ResourceReference;
import org.apache.wicket.spring.injection.annot.SpringBean;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

/**
 * De lijst van alle dossiers als JSON (UUID, aangemaakt op, ingediend op en status), gemount op
 * {@code /beheer/dossiers/json} en bereikbaar voor dezelfde rollen als de dossierpagina
 * {@link DossierAdministrationPage}. Bevat geen persoonsgegevens en komt daarom niet in het inzagelog. Wordt gebruikt
 * door RPA en virtuele assistenten; zie {@code docs/json-endpoints.md}.
 */
public class DossiersJsonResourceReference extends ResourceReference {

    public DossiersJsonResourceReference() {
        super(DossiersJsonResourceReference.class, "dossiers-json");
    }

    @Override
    public IResource getResource() {
        return new DossiersJsonResource();
    }

    /**
     * Een resource valt niet onder de {@code @AuthorizeInstantiation} van de beheerpagina's; dezelfde rollen dus
     * hier.
     */
    @AuthorizeResource({Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER, Roles.WERKVERDELER, Roles.PLANNER,
            Roles.MEDEWERKER})
    private static class DossiersJsonResource extends AbstractResource {

        private static final JsonMapper JSON = JsonMapper.builder()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .build();

        @SpringBean
        private DossierAdministrationService dossierAdministrationService;

        DossiersJsonResource() {
            Injector.get().inject(this);
        }

        @Override
        protected ResourceResponse newResourceResponse(Attributes attributes) {
            byte[] json = JSON.writeValueAsBytes(dossierAdministrationService.findOverzicht());

            ResourceResponse response = new ResourceResponse();
            response.setContentType("application/json");
            response.setTextEncoding(StandardCharsets.UTF_8.name());
            response.setFileName("dossiers.json");
            response.setContentDisposition(ContentDisposition.INLINE);
            response.setContentLength(json.length);
            response.disableCaching();
            response.setWriteCallback(new WriteCallback() {
                @Override
                public void writeData(Attributes attributes) {
                    attributes.getResponse().write(json);
                }
            });
            return response;
        }
    }
}
