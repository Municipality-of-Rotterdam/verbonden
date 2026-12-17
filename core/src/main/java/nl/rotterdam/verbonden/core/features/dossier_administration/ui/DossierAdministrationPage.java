package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.administration_common.RdFormFieldSelect;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.BehandelaarFilter;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.features.dossier_import.ui.DossierImportPage;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.AanmaakKanaal;
import nl.rotterdam.nl_design_system.wicket.components.button.RdAjaxButton;
import nl.rotterdam.nl_design_system.wicket.components.form_field_text_input.RdFormFieldTextInput;
import nl.rotterdam.nl_design_system.wicket.components.table.RdDataTable;
import nl.rotterdam.verbonden.core.identity.Roles;
import nl.rotterdam.verbonden.core.identity.CurrentUserProvider;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.form.AjaxFormComponentUpdatingBehavior;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.extensions.markup.html.repeater.data.grid.ICellPopulator;
import org.apache.wicket.extensions.markup.html.repeater.data.sort.SortOrder;
import org.apache.wicket.extensions.markup.html.repeater.data.table.AbstractColumn;
import org.apache.wicket.extensions.markup.html.repeater.data.table.IColumn;
import org.apache.wicket.extensions.markup.html.repeater.util.SortableDataProvider;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.util.ListModel;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.io.Serializable;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

@AuthorizeInstantiation({Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER, Roles.WERKVERDELER, Roles.PLANNER, Roles.MEDEWERKER})
public class DossierAdministrationPage extends AdministrationBasePage {

    @SpringBean
    private DossierWorkflowService workflowService;
    @SpringBean
    private CurrentUserProvider currentUserProvider;

    private static final int DOSSIERS_PER_PAGINA = 20;

    private static final DateTimeFormatter DATUM_TIJD_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final Model<String> zoektermModel = Model.of("");
    private static final FilterOptie ALLE_DOSSIERS =
            new FilterOptie(BehandelaarFilter.ALLE_DOSSIERS, null, "- alle dossiers -");

    private final Model<FilterOptie> behandelaarModel = Model.of(ALLE_DOSSIERS);
    private final ListModel<UUID> geselecteerdeDossiers = new ListModel<>(new ArrayList<>());

    private final Model<KanaalOptie> kanaalModel = Model.of(KanaalOptie.ALLE_KANALEN);

    private final RdDataTable<ListDossierDto, String> dossierTable;
    private WorkflowToewijzingPanel toewijzing;
    private RdFormFieldSelect<FilterOptie> behandelaarFilter;

    public DossierAdministrationPage() {
        dossierTable = buildDossierTable();
        dossierTable.setOutputMarkupId(true);

        Form<?> zoekForm = new Form<>("zoekForm");
        RdFormFieldTextInput<String> zoektermVeld = new RdFormFieldTextInput<>("zoektermVeld", zoektermModel,
                Model.of("Zoeken"),
                Model.of("Zoek op dossiernummer, dossier-ID, BSN, persoonsnummer of achternaam"));
        zoektermVeld.withTextInput((textField, formField) -> textField.add(new AjaxFormComponentUpdatingBehavior("change") {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                selectieWissen(target);
            }
        }));
        zoekForm.add(zoektermVeld);
        behandelaarFilter = new RdFormFieldSelect<>("behandelaarFilter",
                behandelaarModel, Model.of("Behandelaar"),
                LoadableDetachableModel.of(() -> {
                    List<FilterOptie> opties = new ArrayList<>();
                    opties.add(ALLE_DOSSIERS);
                    opties.add(new FilterOptie(BehandelaarFilter.GEEN_BEHANDELAAR, null, "- geen behandelaar -"));
                    opties.add(new FilterOptie(BehandelaarFilter.ALLE_BEHANDELAARS, null, "- alle behandelaars -"));
                    workflowService.findBehandelaars().forEach(naam ->
                            opties.add(new FilterOptie(BehandelaarFilter.SPECIFIEK, naam, naam)));
                    return opties;
                }),
                new LambdaChoiceRenderer<>(FilterOptie::label, FilterOptie::id));
        behandelaarFilter.getInput().add(new AjaxFormComponentUpdatingBehavior("change") {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                selectieWissen(target);
            }
        });
        behandelaarFilter.setOutputMarkupId(true);
        zoekForm.add(behandelaarFilter);
        RdFormFieldSelect<KanaalOptie> kanaalFilter = new RdFormFieldSelect<>("kanaalFilter", kanaalModel,
                Model.of("Kanaal"), KanaalOptie.alle(), new LambdaChoiceRenderer<>(KanaalOptie::label, KanaalOptie::id));
        kanaalFilter.getInput().add(new AjaxFormComponentUpdatingBehavior("change") {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                selectieWissen(target);
            }
        });
        zoekForm.add(kanaalFilter);
        zoekForm.add(new RdAjaxButton("zoekButton") {
            @Override
            protected void onSubmit(AjaxRequestTarget target) {
                selectieWissen(target);
            }

        });

        pageBody.add(new BookmarkablePageLink<>("nieuwDossierLink", DossierCreatePage.class));
        pageBody.add(new FeedbackPanel("feedback"));
        pageBody.add(new BookmarkablePageLink<>("importLink", DossierImportPage.class)
                .setVisible(magOpenen(DossierImportPage.class)));
        pageBody.add(zoekForm);
        Form<?> actiesForm = new Form<>("actiesForm");
        toewijzing = new WorkflowToewijzingPanel("toewijzing", geselecteerdeDossiers, Model.of(true)) {
            @Override
            protected void naToewijzen() {
                setResponsePage(DossierAdministrationPage.class);
            }
        };
        toewijzing.setOutputMarkupPlaceholderTag(true);
        actiesForm.add(dossierTable, toewijzing);
        pageBody.add(actiesForm);
    }

    private void selectieWissen(AjaxRequestTarget target) {
        // De keuzes in het behandelaarfilter kunnen intussen veranderd zijn; is de gekozen behandelaar verdwenen,
        // dan is de keuze leeg en toont het filter weer alle dossiers
        if (behandelaarModel.getObject() == null) {
            behandelaarModel.setObject(ALLE_DOSSIERS);
        }
        target.add(behandelaarFilter);
        geselecteerdeDossiers.getObject().clear();
        toewijzing.vergeetBevestiging();
        dossierTable.setCurrentPage(0);
        target.add(dossierTable);
        if (toewijzing.isVisibleInHierarchy()) {
            target.add(toewijzing.bevestiging());
        }
    }

    private RdDataTable<ListDossierDto, String> buildDossierTable() {
        List<IColumn<ListDossierDto, String>> columns = new ArrayList<>();

        columns.add(new AbstractColumn<>(Model.of("Selectie")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId, IModel<ListDossierDto> rowModel) {
                cellItem.add(new SelectieFragment(componentId, rowModel));
            }
        });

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

        columns.add(new AbstractColumn<>(Model.of("Behandelaar")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId, IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(dto ->
                        dto.behandelaar() != null ? dto.behandelaar() : "-")));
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
                // Op de laatste pagina is count kleiner dan het aantal per pagina; reken de pagina daarom uit met
                // het aantal per pagina van de tabel, anders klopt de offset niet.
                int perPagina = (int) dossierTable.getItemsPerPage();
                PageRequest pageRequest = PageRequest.of((int) (first / perPagina), perPagina,
                        Sort.by(direction, sortProperty));
                return workflowService.search(zoektermModel.getObject(), kanaalModel.getObject().kanaal(),
                        gekozenBehandelaar().filter(), gekozenBehandelaar().behandelaar(),
                        pageRequest).iterator();
            }

            @Override
            public long size() {
                return workflowService.count(zoektermModel.getObject(), kanaalModel.getObject().kanaal(),
                        gekozenBehandelaar().filter(), gekozenBehandelaar().behandelaar());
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
     * Een keuze in het kanaalfilter; {@link #ALLE_KANALEN} filtert niet.
     */
    private record KanaalOptie(AanmaakKanaal kanaal, String label) implements Serializable {
        static final KanaalOptie ALLE_KANALEN = new KanaalOptie(null, "Alle kanalen");

        static List<KanaalOptie> alle() {
            List<KanaalOptie> opties = new ArrayList<>();
            opties.add(ALLE_KANALEN);
            for (AanmaakKanaal kanaal : AanmaakKanaal.values()) {
                opties.add(new KanaalOptie(kanaal, kanaal.getLabel()));
            }
            return opties;
        }

        String id() {
            return kanaal == null ? "ALLE" : kanaal.name();
        }
    }

    /**
     * De keuze in het behandelaarfilter. Verdwijnt de gekozen behandelaar uit de lijst, omdat iemand anders zijn
     * laatste dossier heeft overgedragen, dan is de keuze leeg en toont de pagina weer alle dossiers.
     */
    private FilterOptie gekozenBehandelaar() {
        FilterOptie keuze = behandelaarModel.getObject();
        return keuze != null ? keuze : ALLE_DOSSIERS;
    }

    private record FilterOptie(BehandelaarFilter filter, String behandelaar, String label) implements Serializable {
        String id() {
            return filter.name() + (behandelaar == null ? "" : ":" + behandelaar);
        }
    }

    private final class SelectieFragment extends Fragment {
        SelectieFragment(String id, IModel<ListDossierDto> dtoModel) {
            super(id, "selectieFragment", DossierAdministrationPage.this, dtoModel);
            UUID dossierId = dtoModel.getObject().dossierId();
            IModel<Boolean> geselecteerd = new IModel<>() {
                @Override
                public Boolean getObject() {
                    return geselecteerdeDossiers.getObject().contains(dossierId);
                }

                @Override
                public void setObject(Boolean waarde) {
                    List<UUID> selectie = geselecteerdeDossiers.getObject();
                    boolean gewijzigd = Boolean.TRUE.equals(waarde) ? !selectie.contains(dossierId)
                            : selectie.contains(dossierId);
                    if (gewijzigd) {
                        if (Boolean.TRUE.equals(waarde)) {
                            selectie.add(dossierId);
                        } else {
                            selectie.remove(dossierId);
                        }
                        toewijzing.vergeetBevestiging();
                    }
                }
            };
            CheckBox check = new CheckBox("selecteer", geselecteerd);
            check.setVisible(WorkflowActies.magToewijzen(currentUserProvider.getCurrentUser()));
            check.setEnabled(WorkflowActies.magToegewezenWorden(dtoModel.getObject().status()));
            check.add(new AjaxFormComponentUpdatingBehavior("change") {
                @Override
                protected void onUpdate(AjaxRequestTarget target) {
                    target.add(toewijzing.bevestiging());
                }
            });
            add(check);
        }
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
