package nl.rotterdam.verbonden.core.identity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityContextSysteemTaakUitvoerderTest {

    private final SecurityContextSysteemTaakUitvoerder uitvoerder = new SecurityContextSysteemTaakUitvoerder();

    private final CurrentUserProvider currentUserProvider = new SecurityContextCurrentUserProvider();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void zonderIngelogdeGebruiker_isDeTaakDeGebruikerTijdensHetWerk_enDaarnaNiemand() {
        AuthenticatedUser gebruiker = uitvoerder.voerUitAlsSysteem("taak", currentUserProvider::getCurrentUser);

        assertThat(gebruiker.getUserId()).isEqualTo("taak");
        assertThat(gebruiker.getRoles()).isEmpty();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void metIngelogdeGebruiker_isDeTaakDeGebruikerTijdensHetWerk_enDaarnaWeerDeIngelogdeGebruiker() {
        Authentication medewerker = UsernamePasswordAuthenticationToken.authenticated(
                "medewerker", null, AuthorityUtils.createAuthorityList("ROLE_BEHEER"));
        SecurityContextHolder.getContext().setAuthentication(medewerker);

        AuthenticatedUser gebruiker = uitvoerder.voerUitAlsSysteem("taak", currentUserProvider::getCurrentUser);

        assertThat(gebruiker.getUserId()).isEqualTo("taak");
        assertThat(gebruiker.getRoles()).isEmpty();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(medewerker);
    }

    @Test
    void zetDeGebruikerOokTerugAlsHetWerkFaalt() {
        assertThatThrownBy(() -> uitvoerder.voerUitAlsSysteem("taak", () -> {
            throw new IllegalStateException("mislukt");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
