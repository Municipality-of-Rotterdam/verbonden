package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import org.apache.wicket.AttributeModifier;
import org.apache.wicket.extensions.markup.html.tabs.AbstractTab;
import org.apache.wicket.extensions.markup.html.tabs.TabbedPanel;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.model.Model;

import java.util.List;
import java.util.UUID;

/**
 * De tabs van de detailpagina van een dossier. Elke tab is een gewone link naar de detailpagina met de tab in de URL
 * ({@link DossierBeheerBasePage#parametersVoor(UUID, DossierTab)}): de gekozen tab blijft zo bewaard bij herladen,
 * de terugknop, en wanneer een actie terugkeert naar de detailpagina. Alleen de inhoud van de gekozen tab wordt
 * opgebouwd.
 */
class DossierTabbedPanel extends TabbedPanel<DossierTabbedPanel.Tab> {

    private final UUID dossierId;

    DossierTabbedPanel(String id, UUID dossierId, List<Tab> tabs, DossierTab gekozen) {
        super(id, tabs);
        this.dossierId = dossierId;
        for (int i = 0; i < tabs.size(); i++) {
            if (tabs.get(i).getDossierTab() == gekozen) {
                setSelectedTab(i);
            }
        }
    }

    @Override
    protected WebMarkupContainer newLink(String linkId, int index) {
        BookmarkablePageLink<Void> link = new BookmarkablePageLink<>(linkId, DossierDetailPage.class,
                DossierBeheerBasePage.parametersVoor(dossierId, getTabs().get(index).getDossierTab()));
        link.add(AttributeModifier.replace("aria-current", () -> index == getSelectedTab() ? "page" : null));
        return link;
    }

    @Override
    protected String getTabContainerCssClass() {
        return "rd-dossier-tabs";
    }

    @Override
    protected String getSelectedTabCssClass() {
        return "rd-dossier-tabs__keuze--gekozen";
    }

    @Override
    protected String getLastTabCssClass() {
        return "";
    }

    /** Een tab met de inhoud die {@link #getPanel(String)} pas maakt als de tab gekozen is. */
    abstract static class Tab extends AbstractTab {

        private final DossierTab dossierTab;

        Tab(DossierTab dossierTab) {
            super(Model.of(dossierTab.getLabel()));
            this.dossierTab = dossierTab;
        }

        DossierTab getDossierTab() {
            return dossierTab;
        }
    }
}
