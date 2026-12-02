package nl.rotterdam.verbonden.core.features.dossier_administration.ui;

import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierAdministrationService;
import nl.rotterdam.verbonden.core.features.dossier_administration.application.DossierWorkflowService;
import nl.rotterdam.verbonden.core.features.dossier_administration.domain.ListDossierDto;
import nl.rotterdam.verbonden.core.features.marriage_intake.domain.DossierStatus;
import nl.rotterdam.nl_design_system.wicket.components.button.RdAjaxButton;
import nl.rotterdam.nl_design_system.wicket.components.button.RdButtonAppearance;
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
import org.apache.wicket.markup.html.form.DropDownChoice;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.util.ListModel;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

@AuthorizeInstantiation({Roles.BEHEER, Roles.SUPERUSER, Roles.KEYUSER, Roles.WERKVERDELER, Roles.PLANNER, Roles.MEDEWERKER})
public class DossierAdministrationPage extends AdministrationBasePage {

    @SpringBean
    private DossierAdministrationService dossierAdministrationService;

    @SpringBean
    private DossierWorkflowService workflowService;
    @SpringBean
    private CurrentUserProvider currentUserProvider;

    private static final DateTimeFormatter DATUM_TIJD_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final Model<String> zoektermModel = Model.of("");
    private final Model<String> behandelaarModel = Model.of();
    private final ListModel<UUID> geselecteerdeDossiers = new ListModel<>(new ArrayList<>());

    private final RdDataTable<ListDossierDto, String> dossierTable;
    private WorkflowToewijzingPanel toewijzing;

    public DossierAdministrationPage() {
        String eigenId = currentUserProvider.getCurrentUser().getUserId();
        if (workflowService.findBehandelaars().contains(eigenId)) {
            behandelaarModel.setObject(eigenId);
        }
        dossierTable = buildDossierTable();
        dossierTable.setOutputMarkupId(true);

        Form<?> zoekForm = new Form<>("zoekForm");
        TextField<String> zoektermVeld = new TextField<>("zoektermVeld", zoektermModel);
        zoektermVeld.add(new AjaxFormComponentUpdatingBehavior("change") {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                selectieWissen(target);
            }
        });
        zoekForm.add(zoektermVeld);
        DropDownChoice<String> behandelaarFilter = new DropDownChoice<>("behandelaarFilter", behandelaarModel,
                LoadableDetachableModel.of(() -> workflowService.findBehandelaars())) {
            @Override
            protected String getNullValidDisplayValue() {
                return "Alle behandelaars";
            }
        };
        behandelaarFilter.setNullValid(true);
        behandelaarFilter.add(new AjaxFormComponentUpdatingBehavior("change") {
            @Override
            protected void onUpdate(AjaxRequestTarget target) {
                selectieWissen(target);
            }
        });
        zoekForm.add(behandelaarFilter);
        zoekForm.add(new RdAjaxButton("zoekButton") {
            @Override
            protected void onSubmit(AjaxRequestTarget target) {
                selectieWissen(target);
            }

        });

        pageBody.add(new BookmarkablePageLink<>("nieuwDossierLink", DossierCreatePage.class));
        pageBody.add(new FeedbackPanel("feedback"));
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

        columns.add(new AbstractColumn<>(Model.of("Dossier ID")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new DossierLinkFragment(componentId, rowModel));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("BSN 1")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.bsn1() != null ? dto.bsn1().getValue() : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("BSN 2")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(dto -> {
                    if (dto.bsn2() != null) {
                        return dto.bsn2().getValue();
                    }
                    // Partner 2 zonder BSN: toon het persoonsnummer uit het paspoort
                    return dto.persoonsnummer2() != null ? dto.persoonsnummer2().getValue() + " (paspoort)" : "";
                })));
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

        columns.add(new AbstractColumn<>(Model.of("Ceremonie"), "ceremonieSoort") {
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

        columns.add(new AbstractColumn<>(Model.of("Werkstatus")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId, IModel<ListDossierDto> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(dto -> dto.workflowStatus().getLabel())));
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

        columns.add(new AbstractColumn<>(Model.of("Acties")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListDossierDto>> cellItem,
                                     String componentId,
                                     IModel<ListDossierDto> rowModel) {
                cellItem.add(new ActiesFragment(componentId, rowModel));
            }
        });

        SortableDataProvider<ListDossierDto, String> provider = new SortableDataProvider<>() {
            @Override
            public Iterator<? extends ListDossierDto> iterator(long first, long count) {
                boolean ascending = getSort() == null || getSort().isAscending();
                String sortProperty = getSort() != null ? getSort().getProperty() : "aangemaaktOp";
                Sort.Direction direction = ascending ? Sort.Direction.ASC : Sort.Direction.DESC;
                int pageSize = count > 0 ? (int) count : 20;
                int pageNumber = pageSize > 0 ? (int) (first / pageSize) : 0;
                PageRequest pageRequest = PageRequest.of(pageNumber, pageSize,
                        Sort.by(direction, sortProperty));
                Page<ListDossierDto> page = workflowService.search(
                        zoektermModel.getObject(), behandelaarModel.getObject(), pageRequest);
                return page.iterator();
            }

            @Override
            public long size() {
                return workflowService.count(zoektermModel.getObject(), behandelaarModel.getObject());
            }

            @Override
            public IModel<ListDossierDto> model(ListDossierDto dto) {
                return Model.of(dto);
            }
        };
        provider.setSort("aangemaaktOp", SortOrder.DESCENDING);

        return new RdDataTable<>("dossierTable", columns, provider, 20);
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
     * Het dossier-ID als link naar de detailpagina.
     */
    private final class DossierLinkFragment extends Fragment {

        DossierLinkFragment(String id, IModel<ListDossierDto> dtoModel) {
            super(id, "dossierLinkFragment", DossierAdministrationPage.this, dtoModel);
            BookmarkablePageLink<Void> link = new BookmarkablePageLink<>("link", DossierDetailPage.class,
                    DossierBeheerBasePage.parametersVoor(dtoModel.getObject().dossierId()));
            link.add(new Label("dossierId", dtoModel.getObject().dossierId().toString()));
            add(link);
        }
    }

    /**
     * Accepteren / afwijzen — alleen voor dossiers die door de burger zijn ingediend.
     */
    private final class ActiesFragment extends Fragment {

        ActiesFragment(String id, IModel<ListDossierDto> dtoModel) {
            super(id, "actiesFragment", DossierAdministrationPage.this, dtoModel);
            setVisible(dtoModel.getObject().status() == DossierStatus.INGEDIEND);

            RdAjaxButton accepteerButton = new RdAjaxButton("accepteerButton", Model.of("Accepteren")) {
                @Override
                protected void onSubmit(AjaxRequestTarget target) {
                    dossierAdministrationService.accepteer(dtoModel.getObject().dossierId());
                    target.add(dossierTable);
                }
            };
            accepteerButton.setAppearance(RdButtonAppearance.PRIMARY_ACTION);

            RdAjaxButton wijsAfButton = new RdAjaxButton("wijsAfButton", Model.of("Afwijzen")) {
                @Override
                protected void onSubmit(AjaxRequestTarget target) {
                    dossierAdministrationService.wijsAf(dtoModel.getObject().dossierId());
                    target.add(dossierTable);
                }
            };
            wijsAfButton.setAppearance(RdButtonAppearance.SECONDARY_ACTION);

            add(accepteerButton, wijsAfButton);
        }
    }
}
