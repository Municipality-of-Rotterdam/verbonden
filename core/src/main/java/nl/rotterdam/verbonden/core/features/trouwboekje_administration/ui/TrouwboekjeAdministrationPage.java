package nl.rotterdam.verbonden.core.features.trouwboekje_administration.ui;

import nl.rotterdam.verbonden.core.administration_common.AdministrationBasePage;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.application.TrouwboekjeAdministrationService;
import nl.rotterdam.verbonden.core.features.trouwboekje_administration.domain.ListTrouwboekjeDto;
import nl.rotterdam.nl_design_system.rotterdam_extensions.wicket.components.rotterdam_icon.RotterdamIconBehavior;
import nl.rotterdam.nl_design_system.wicket.components.icon_button.RdIconAjaxButtonBorder;
import nl.rotterdam.nl_design_system.wicket.components.table.RdDataTable;
import nl.rotterdam.verbonden.core.identity.Roles;
import org.apache.wicket.authroles.authorization.strategies.role.annotations.AuthorizeInstantiation;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.extensions.markup.html.repeater.data.grid.ICellPopulator;
import org.apache.wicket.extensions.markup.html.repeater.data.sort.SortOrder;
import org.apache.wicket.extensions.markup.html.repeater.data.table.AbstractColumn;
import org.apache.wicket.extensions.markup.html.repeater.data.table.IColumn;
import org.apache.wicket.extensions.markup.html.repeater.util.SortableDataProvider;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.panel.FeedbackPanel;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.ResourceModel;
import org.apache.wicket.model.StringResourceModel;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

@AuthorizeInstantiation({Roles.BEHEER, Roles.SUPERUSER})
public class TrouwboekjeAdministrationPage extends AdministrationBasePage {

    private static final String BEWERKEN_LABEL = "Bewerken";
    private static final String VERWIJDEREN_LABEL = "Verwijderen";

    @SpringBean
    private TrouwboekjeAdministrationService trouwboekjeAdministrationService;

    private final FeedbackPanel feedback;

    public TrouwboekjeAdministrationPage() {
        feedback = new FeedbackPanel("feedback");
        feedback.setOutputMarkupId(true);
        pageBody.add(feedback);
        pageBody.add(new BookmarkablePageLink<>("nieuwExtraLink", TrouwboekjeCreatePage.class));
        pageBody.add(buildExtrasTable());
    }

    private Form<Void> buildExtrasTable() {
        List<IColumn<ListTrouwboekjeDto, String>> columns = new ArrayList<>();

        columns.add(new AbstractColumn<>(Model.of("Afbeelding")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListTrouwboekjeDto>> cellItem,
                                     String componentId,
                                     IModel<ListTrouwboekjeDto> rowModel) {
                cellItem.add(new AfbeeldingFragment(componentId, rowModel));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Naam"), "naam") {
            @Override
            public void populateItem(Item<ICellPopulator<ListTrouwboekjeDto>> cellItem,
                                     String componentId,
                                     IModel<ListTrouwboekjeDto> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(ListTrouwboekjeDto::naam)));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Prijs"), "prijs") {
            @Override
            public void populateItem(Item<ICellPopulator<ListTrouwboekjeDto>> cellItem,
                                     String componentId,
                                     IModel<ListTrouwboekjeDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.prijs() != null ? dto.prijs().format() : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Startdatum"), "startdatum") {
            @Override
            public void populateItem(Item<ICellPopulator<ListTrouwboekjeDto>> cellItem,
                                     String componentId,
                                     IModel<ListTrouwboekjeDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.startdatum() != null ? dto.startdatum().toString() : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Einddatum"), "einddatum") {
            @Override
            public void populateItem(Item<ICellPopulator<ListTrouwboekjeDto>> cellItem,
                                     String componentId,
                                     IModel<ListTrouwboekjeDto> rowModel) {
                cellItem.add(new Label(componentId,
                        rowModel.map(dto -> dto.einddatum() != null ? dto.einddatum().toString() : "")));
            }
        });

        columns.add(new AbstractColumn<>(new ResourceModel("trouwboekje.beheer.kolom.verwijderd"), "verwijderd") {
            @Override
            public void populateItem(Item<ICellPopulator<ListTrouwboekjeDto>> cellItem,
                                     String componentId,
                                     IModel<ListTrouwboekjeDto> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(dto -> dto.verwijderd()
                        ? getString("trouwboekje.beheer.verwijderd.ja") : "")));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Acties")) {
            @Override
            public void populateItem(Item<ICellPopulator<ListTrouwboekjeDto>> cellItem,
                                     String componentId,
                                     IModel<ListTrouwboekjeDto> rowModel) {
                cellItem.add(new ActiesFragment(componentId, rowModel));
            }
        });

        SortableDataProvider<ListTrouwboekjeDto, String> provider = new SortableDataProvider<>() {
            private transient List<ListTrouwboekjeDto> cachedList;

            private List<ListTrouwboekjeDto> getList() {
                if (cachedList == null) {
                    cachedList = new ArrayList<>(trouwboekjeAdministrationService.findAll());
                }
                return cachedList;
            }

            @Override
            public Iterator<? extends ListTrouwboekjeDto> iterator(long first, long count) {
                List<ListTrouwboekjeDto> list = new ArrayList<>(getList());
                if (getSort() != null) {
                    list.sort(comparatorFor(getSort().getProperty(), getSort().isAscending()));
                }
                return list.stream().skip(first).limit(count > 0 ? count : list.size()).iterator();
            }

            @Override
            public long size() {
                return trouwboekjeAdministrationService.count();
            }

            @Override
            public IModel<ListTrouwboekjeDto> model(ListTrouwboekjeDto dto) {
                return Model.of(dto);
            }
        };
        provider.setSort("naam", SortOrder.ASCENDING);

        Form<Void> form = new Form<>("actionsForm");
        form.add(new RdDataTable<>("extrasTable", columns, provider, 20));
        return form;
    }

    private static Comparator<ListTrouwboekjeDto> comparatorFor(String property, boolean ascending) {
        Comparator<ListTrouwboekjeDto> comparator = switch (property) {
            case "prijs" -> Comparator.comparing(ListTrouwboekjeDto::prijs, Comparator.nullsLast(Comparator.naturalOrder()));
            case "startdatum" -> Comparator.comparing(ListTrouwboekjeDto::startdatum, Comparator.nullsLast(Comparator.naturalOrder()));
            case "einddatum" -> Comparator.comparing(ListTrouwboekjeDto::einddatum, Comparator.nullsLast(Comparator.naturalOrder()));
            case "verwijderd" -> Comparator.comparing(ListTrouwboekjeDto::verwijderd)
                    .thenComparing(ListTrouwboekjeDto::naam, Comparator.nullsLast(Comparator.naturalOrder()));
            default -> Comparator.comparing(ListTrouwboekjeDto::naam, Comparator.nullsLast(Comparator.naturalOrder()));
        };
        return ascending ? comparator : comparator.reversed();
    }

    private final class AfbeeldingFragment extends Fragment {

        AfbeeldingFragment(String id, IModel<ListTrouwboekjeDto> model) {
            super(id, "afbeeldingFragment", TrouwboekjeAdministrationPage.this, model);

            ListTrouwboekjeDto dto = model.getObject();
            boolean heeftAfbeelding = dto.afbeelding() != null && !dto.afbeelding().isBlank();
            add(new WebMarkupContainer("afbeelding")
                    .add(AttributeModifier.replace("src", heeftAfbeelding ? opgeslagenUrl(dto.afbeelding()) : ""))
                    .add(AttributeModifier.replace("alt", "Afbeelding van trouwboekje " + dto.naam()))
                    .setVisible(heeftAfbeelding));
        }
    }

    private final class ActiesFragment extends Fragment {

        ActiesFragment(String id, IModel<ListTrouwboekjeDto> model) {
            super(id, "actiesFragment", TrouwboekjeAdministrationPage.this, model);

            add(
                    new RdIconAjaxButtonBorder("bewerkLink", Model.of(BEWERKEN_LABEL)) {
                        @Override
                        protected void onInitialize() {
                            super.onInitialize();
                            add(new WebMarkupContainer("icon")
                                    .add(RotterdamIconBehavior.EDIT));
                        }

                        @Override
                        protected void onSubmit(AjaxRequestTarget target) {
                            PageParameters updateParams = new PageParameters().add("id", model.getObject().id());
                            setResponsePage(TrouwboekjeUpdatePage.class, updateParams);
                        }
                    }.add(AttributeModifier.replace("title", Model.of(BEWERKEN_LABEL)))
                            .add(AttributeModifier.replace("aria-label", Model.of(BEWERKEN_LABEL))),

                    new RdIconAjaxButtonBorder("verwijderLink", Model.of(VERWIJDEREN_LABEL)) {
                        @Override
                        protected void onInitialize() {
                            super.onInitialize();
                            add(new WebMarkupContainer("icon")
                                    .add(RotterdamIconBehavior.TRASH));
                        }

                        @Override
                        protected void onSubmit(AjaxRequestTarget target) {
                            try {
                                trouwboekjeAdministrationService.delete(model.getObject().id());
                            } catch (DataIntegrityViolationException e) {
                                getPage().error(getString("extra.verwijder.fout.ingebruik"));
                                target.add(feedback);
                                return;
                            }
                            setResponsePage(TrouwboekjeAdministrationPage.class);
                        }
                    }.add(AttributeModifier.replace("title", Model.of(VERWIJDEREN_LABEL)))
                            .add(AttributeModifier.replace("aria-label", Model.of(VERWIJDEREN_LABEL)))
                            .setVisible(!model.getObject().verwijderd()),

                    new RdIconAjaxButtonBorder("herstelLink", new ResourceModel("trouwboekje.beheer.herstellen")) {
                        @Override
                        protected void onInitialize() {
                            super.onInitialize();
                            add(new WebMarkupContainer("icon")
                                    .add(RotterdamIconBehavior.RENEW));
                        }

                        @Override
                        protected void onSubmit(AjaxRequestTarget target) {
                            ListTrouwboekjeDto trouwboekje = model.getObject();
                            trouwboekjeAdministrationService.herstel(trouwboekje.id());
                            getSession().info(new StringResourceModel("trouwboekje.beheer.hersteld")
                                    .setParameters(trouwboekje.naam()).getString());
                            setResponsePage(TrouwboekjeAdministrationPage.class);
                        }
                    }.add(AttributeModifier.replace("title", new ResourceModel("trouwboekje.beheer.herstellen")))
                            .add(AttributeModifier.replace("aria-label", new ResourceModel("trouwboekje.beheer.herstellen")))
                            .setVisible(model.getObject().verwijderd())
            );
        }
    }
}
