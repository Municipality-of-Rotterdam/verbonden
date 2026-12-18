package nl.rotterdam.verbonden.remote_local.features.mock_digid.ui;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import nl.rotterdam.verbonden.core.burger_common.BurgerBasePage;
import nl.rotterdam.verbonden.core.features.marriage_intake.ui.MarriageIntakePage;
import nl.rotterdam.nl_design_system.wicket.components.table.RdDataTable;
import org.apache.wicket.extensions.markup.html.repeater.data.grid.ICellPopulator;
import org.apache.wicket.extensions.markup.html.repeater.data.sort.SortOrder;
import org.apache.wicket.extensions.markup.html.repeater.data.table.AbstractColumn;
import org.apache.wicket.extensions.markup.html.repeater.data.table.IColumn;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.Link;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.extensions.markup.html.repeater.util.SortableDataProvider;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.flow.RedirectToUrlException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

public class MockDigiDLoginPage extends BurgerBasePage {

    private static final HttpSessionRequestCache REQUEST_CACHE = new HttpSessionRequestCache();

    private record TestBurger(String bsn, String naam, String beschrijving) implements Serializable {}

    private static final List<TestBurger> TEST_BURGERS = List.of(
            new TestBurger("999990007", "Van Muiswinkel, Erik Jan", "Woont in Rotterdam, vrijgezel, man"),
            new TestBurger("999990019", "De Vries, Sanne Maria", "Woont in Den Haag, vrijgezel, vrouw"),
            new TestBurger("999990020", "Jansen, Pieter", "Woont in Groningen, getrouwd"),
            new TestBurger("999990202", "Bakker, Willem Adriaan", "Woont in Assen, gescheiden"),
            new TestBurger("999990032", "Dëhlano, Chavéliën",
                    "Woont in Suriname, vrijgezel. Bijzondere naam: Chavéliën Dëhlano"),
            new TestBurger("999990123", "Hofstede, Jan-Diederik, deIII",
                    "Woont in Rotterdam, vrijgezel. Bijzondere naam met komma en romeins cijfer"),
            new TestBurger("999990135", "El Amrani, Yasmina", "Woont in Rotterdam, vrijgezel, vrouw"),
            new TestBurger("999990147", "Öztürk, Mehmet Can", "Geboren in Turkije, Turkse nationaliteit, vrijgezel"),
            new TestBurger("999990159", "Van den Berg, Lotte",
                    "Woont in Schiedam, vrijgezel. Achternaam met tussenvoegsel"),
            new TestBurger("999990160", "Nguyen, Thi Minh Anh",
                    "Geboren in Vietnam, Vietnamese nationaliteit, vrijgezel"),
            new TestBurger("999990172", "Kowalski, Piotr", "Geboren in Polen, Poolse nationaliteit, gescheiden"),
            new TestBurger("999990184", "De Graaf-Smit, Ingrid Johanna", "Weduwe, geboren 1958. Dubbele achternaam"),
            new TestBurger("999990196", "Achterberg, Kees", "Minderjarig (geboren 2010)"),
            new TestBurger("999990214", "Santos Pereira, Ana Beatriz",
                    "Geboren in Brazilië, Braziliaanse nationaliteit. Twee achternamen"),
            new TestBurger("999990226", "Visser, Thomas", "Woont in Rotterdam, geregistreerd partner"),
            new TestBurger("999990238", "Mohamud, Abdirahman Ali",
                    "Geboren in Somalië, Somalische nationaliteit, vrijgezel")
    );

    @Override
    protected IModel<String> getTitleModel() {
        return Model.of("Inloggen - Gemeente Rotterdam");
    }

    public MockDigiDLoginPage() {
        pageBody.add(buildTestBurgersTable());
    }

    private RdDataTable<TestBurger, String> buildTestBurgersTable() {
        List<IColumn<TestBurger, String>> columns = new ArrayList<>();

        columns.add(new AbstractColumn<>(Model.of("Burgerservicenummer")) {
            @Override
            public void populateItem(Item<ICellPopulator<TestBurger>> cellItem,
                                     String componentId,
                                     IModel<TestBurger> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(TestBurger::bsn)));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Naam")) {
            @Override
            public void populateItem(Item<ICellPopulator<TestBurger>> cellItem,
                                     String componentId,
                                     IModel<TestBurger> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(TestBurger::naam)));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("Omschrijving")) {
            @Override
            public void populateItem(Item<ICellPopulator<TestBurger>> cellItem,
                                     String componentId,
                                     IModel<TestBurger> rowModel) {
                cellItem.add(new Label(componentId, rowModel.map(TestBurger::beschrijving)));
            }
        });

        columns.add(new AbstractColumn<>(Model.of("")) {
            @Override
            public void populateItem(Item<ICellPopulator<TestBurger>> cellItem,
                                     String componentId,
                                     IModel<TestBurger> rowModel) {
                cellItem.add(new LoginFragment(componentId, rowModel));
            }
        });

        SortableDataProvider<TestBurger, String> provider = new SortableDataProvider<>() {
            @Override
            public Iterator<? extends TestBurger> iterator(long first, long count) {
                List<TestBurger> list = new ArrayList<>(TEST_BURGERS);
                if (getSort() != null) {
                    Comparator<TestBurger> comparator = switch (getSort().getProperty()) {
                        case "beschrijving" -> Comparator.comparing(TestBurger::beschrijving);
                        default -> Comparator.comparing(TestBurger::bsn);
                    };
                    list.sort(getSort().isAscending() ? comparator : comparator.reversed());
                }
                return list.stream().skip(first).limit(count > 0 ? count : list.size()).iterator();
            }

            @Override
            public long size() {
                return TEST_BURGERS.size();
            }

            @Override
            public IModel<TestBurger> model(TestBurger burger) {
                return Model.of(burger);
            }
        };
        provider.setSort("bsn", SortOrder.ASCENDING);

        return new RdDataTable<>("testBurgersTable", columns, provider, TEST_BURGERS.size());
    }

    private class LoginFragment extends Fragment {
        LoginFragment(String id, IModel<TestBurger> model) {
            super(id, "loginFragment", MockDigiDLoginPage.this);
            add(new Link<Void>("loginLink") {
                @Override
                public void onClick() {
                    loginAs(model.getObject().bsn());
                }
            });
        }
    }

    private void loginAs(String bsn) {
        UsernamePasswordAuthenticationToken token = UsernamePasswordAuthenticationToken.authenticated(bsn, null, List.of(new SimpleGrantedAuthority("ROLE_BURGER")));

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(token);
        SecurityContextHolder.setContext(context);

        HttpServletRequest request = (HttpServletRequest) RequestCycle.get().getRequest().getContainerRequest();
        HttpSession session = request.getSession(true);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

        // Terug naar de pagina die de burger opvroeg voordat Spring Security naar /inloggen omleidde,
        // bijvoorbeeld de uitnodigingslink van de partner
        HttpServletResponse response = (HttpServletResponse) RequestCycle.get().getResponse().getContainerResponse();
        SavedRequest savedRequest = REQUEST_CACHE.getRequest(request, response);
        if (savedRequest != null) {
            REQUEST_CACHE.removeRequest(request, response);
            throw new RedirectToUrlException(zonderContinueParameter(savedRequest.getRedirectUrl()));
        }
        setResponsePage(MarriageIntakePage.class);
    }

    /**
     * Spring Security voegt {@code ?continue} toe aan de bewaarde URL. Die parameter is alleen nodig als de
     * {@code RequestCacheAwareFilter} het bewaarde request moet opruimen; dat gebeurt hierboven al.
     */
    private static String zonderContinueParameter(String url) {
        return UriComponentsBuilder.fromUriString(url).replaceQueryParam("continue").build().toUriString();
    }
}
