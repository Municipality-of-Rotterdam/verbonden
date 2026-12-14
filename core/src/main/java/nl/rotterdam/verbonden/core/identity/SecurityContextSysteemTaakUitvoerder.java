package nl.rotterdam.verbonden.core.identity;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Supplier;

/**
 * Standaardimplementatie van {@link SysteemTaakUitvoerder}: zet tijdens het werk een {@code Authentication} met de
 * naam van de taak en zonder rollen in een nieuwe {@code SecurityContext}. {@link CurrentUserProvider} geeft dan de
 * naam van de taak als gebruiker.
 */
@Component
class SecurityContextSysteemTaakUitvoerder implements SysteemTaakUitvoerder {

    @Override
    public <T> T voerUitAlsSysteem(String taak, Supplier<T> werk) {
        SecurityContext vorige = SecurityContextHolder.getContext();
        SecurityContext systeem = SecurityContextHolder.createEmptyContext();
        systeem.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(taak, null, List.of()));
        SecurityContextHolder.setContext(systeem);
        try {
            return werk.get();
        } finally {
            SecurityContextHolder.setContext(vorige);
        }
    }
}
