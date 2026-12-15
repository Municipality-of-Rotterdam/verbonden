package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_import.ui.DossierImportPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.nl_design_system.wicket.components.button.RdAjaxButton;
import nl.rotterdam.nl_design_system.wicket.components.table.RdDataTable;
import nl.rotterdam.verbonden.core.identity.Roles;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.extensions.markup.html.repeater.data.grid.ICellPopulator;
import org.apache.wicket.extensions.markup.html.repeater.data.sort.SortOrder;
import org.apache.wicket.extensions.markup.html.repeater.data.table.AbstractColumn;
import org.apache.wicket.extensions.markup.html.repeater.data.table.IColumn;
import org.apache.wicket.extensions.markup.html.repeater.util.SortableDataProvider;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.DropDownChoice;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@AuthorizeInstantiation({Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER, Roles.WERKVERDELER, Roles.PLANNER, Roles.MEDEWERKER})
public class DossierAdministrationPage extends AdministrationBasePage {

    @SpringBean
    private DossierAdministrationService dossierAdministrationService;

    private static final int DOSSIERS_PER_PAGINA = 20;

    private static final DateTimeFormatter DATUM_TIJD_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final Model<String> zoektermModel = Model.of("");

    private final Model<AanmaakKanaal> kanaalModel = Model.of();

    private final RdDataTable<ListDossierDto, String> dossierTable;

    public DossierAdministrationPage() {
        dossierTable = buildDossierTable();
        dossierTable.setOutputMarkupId(true);

        Form<?> zoekForm = new Form<>("zoekForm");
        zoekForm.add(new TextField<>("zoektermVeld", zoektermModel));
        zoekForm.add(new DropDownChoice<>("kanaalVeld", kanaalModel, List.of(AanmaakKanaal.values()),
                new LambdaChoiceRenderer<>(AanmaakKanaal::getLabel, (AanmaakKanaal k) -> k.name()))
                .setNullValid(true));
        zoekForm.add(new RdAjaxButton("zoekButton") {
            @Override
            protected void onSubmit(AjaxRequestTarget target) {
                target.add(dossierTable);
            }

        });

        pageBody.add(new BookmarkablePageLink<>("nieuwDossierLink", DossierCreatePage.class));
        pageBody.add(new BookmarkablePageLink<>("importLink", DossierImportPage.class)
                .setVisible(magOpenen(DossierImportPage.class)));
        pageBody.add(zoekForm);
        pageBody.add(dossierTable);
    }

    private RdDataTable<ListDossierDto, String> buildDossierTable() {
        List<IColumn<ListDossierDto, String>> columns = new ArrayList<>();

        columns.add(new AbstractColumn<>(Model.of("Dossiernummer"), "dossiernummer") {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new DossierLinkFragment(componentId, rowModel));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Partner 1")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(ListDossierDto::naamPartner1)));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Partner 2")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(ListDossierDto::naamPartner2)));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Registratietype"), "registratieType") {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.registratieType() != null ? dto.registratieType().getLabel() : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Ceremonie"), "huwelijkstype.soort") {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.ceremonieSoort() != null ? dto.ceremonieSoort().getLabel() : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Kanaal"), "kanaal") {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.kanaal() != null ? dto.kanaal().getLabel() : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Aangemaakt op"), "aangemaaktOp") {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.aangemaaktOp() != null
                                ? dto.aangemaaktOp().format(DATUM_TIJD_FORMATTER) : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Status"), "status") {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.status() != null ? dto.status().getLabel() : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Ingediend op"), "ingediendOp") {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.ingediendOp() != null
                                ? dto.ingediendOp().format(DATUM_TIJD_FORMATTER) : "")));
            }
        });

        SortableDataProvider<ListDossierDto, String> provider = new SortableDataProvider<>() {
            @Override
            public Iterator<? extends ListDossierDto> iterator(long first, long count) {
                boolean ascending = getSort() == null || getSort().isAscending();
                String sortProperty = getSort() != null ? getSort().getProperty() : "aangemaaktOp";
                Sort.Direction direction = ascending ? Sort.Direction.ASC : Sort.Direction.DESC;
                // Op de laatste pagina is count kleiner dan DOSSIERS_PER_PAGINA; reken de pagina daarom uit met
                // het vaste aantal per pagina, anders klopt de offset niet.
                PageRequest pageRequest = PageRequest.of((int) (first / DOSSIERS_PER_PAGINA), DOSSIERS_PER_PAGINA,
                        Sort.by(direction, sortProperty));
                return dossierAdministrationService.search(zoektermModel.getObject(), kanaalModel.getObject(),
                        pageRequest).iterator();
            }

            @Override
            public long size() {
                return dossierAdministrationService.count(zoektermModel.getObject(), kanaalModel.getObject());
            }

            @Override
            public IModel<ListDossierDto> model(ListDossierDto dto) {
                return Model.of(dto);
            }
        };
        provider.setSort("aangemaaktOp", SortOrder.DESCENDING);

        return new RdDataTable<>("dossierTable", columns, provider, DOSSIERS_PER_PAGINA);
    }

    /**
     * Het dossiernummer als link naar de detailpagina.
     */
    private final class DossierLinkFragment extends Fragment {

        DossierLinkFragment(String id, IModel<ListDossierDto> dtoModel) {
            super(id, "dossierLinkFragment", DossierAdministrationPage.this, dtoModel);
            BookmarkablePageLink<Void> link = new BookmarkablePageLink<>("link", DossierDetailPage.class,
                    DossierBeheerBasePage.parametersVoor(dtoModel.getObject().dossierId()));
            link.add(new Label("dossiernummer", dtoModel.getObject().dossiernummer()));
            add(link);
        }
    }

}
