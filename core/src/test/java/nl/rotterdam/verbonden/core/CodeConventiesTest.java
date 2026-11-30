package nl.rotterdam.verbonden.core;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import nl.rotterdam.verbonden.core.ui.VerbondenBasePage;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.markup.html.form.Form;

import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;

/**
 * Bewaakt de mechanische codeconventies, zodat ze niet als tekst in CODING_STANDARDS.md hoeven te staan.
 */
@AnalyzeClasses(packagesOf = CodeConventiesTest.class, importOptions = ImportOption.DoNotIncludeTests.class)
class CodeConventiesTest {

    private static final Set<String> WRAPPER_TYPES = Set.of(
            Long.class.getName(), Integer.class.getName(), Boolean.class.getName(), Short.class.getName(),
            Byte.class.getName(), Double.class.getName(), Float.class.getName(), Character.class.getName());

    /** Het thema van de gemeente wordt op één plek geactiveerd, zodat het later uit de configuratie kan komen. */
    @ArchTest
    static final ArchRule alleenVerbondenBasePageActiveertHetThema = noClasses()
            .that().doNotHaveFullyQualifiedName(VerbondenBasePage.class.getName())
            .should().dependOnClassesThat().resideInAPackage("nl.rotterdam.nl_design_system.rotterdam_css.wicket..")
            .because("het thema wordt alleen in VerbondenBasePage geactiveerd");

    @ArchTest
    static final ArchRule elkePaginaErftVanVerbondenBasePage = classes()
            .that().areAssignableTo(WebPage.class)
            .and().doNotHaveFullyQualifiedName(VerbondenBasePage.class.getName())
            .should().beAssignableTo(VerbondenBasePage.class)
            .because("VerbondenBasePage zet het thema, de favicon en de CSP-nonce voor elke pagina");

    @ArchTest
    static final ArchRule geenSerialVersionUid = noFields()
            .should().haveName("serialVersionUID")
            .because("we gebruiken Java-serialisatie niet voor achterwaartse compatibiliteit");

    /** Een formulier met eigen gedrag is een private inner class met een naam, geen anonieme klasse. */
    @ArchTest
    static final ArchRule formulierenZijnPrivateInnerClasses = classes()
            .that().areAssignableTo(Form.class)
            .should().bePrivate()
            .andShould().beMemberClasses();

    @ArchTest
    static final ArchRule servicesEnRepositoriesGebruikenPrimitieven = classes()
            .that().resideInAnyPackage("..application..", "..repository..")
            .and().areInterfaces()
            .should(new ArchCondition<>("primitieven gebruiken in plaats van wrapper-typen (long, niet Long)") {
                @Override
                public void check(JavaClass javaClass, ConditionEvents events) {
                    for (JavaMethod method : javaClass.getMethods()) {
                        method.getRawParameterTypes().stream()
                                .filter(type -> WRAPPER_TYPES.contains(type.getName()))
                                .forEach(type -> events.add(SimpleConditionEvent.violated(method,
                                        method.getFullName() + " heeft een parameter van type " + type.getSimpleName())));
                        if (WRAPPER_TYPES.contains(method.getRawReturnType().getName())) {
                            events.add(SimpleConditionEvent.violated(method,
                                    method.getFullName() + " geeft " + method.getRawReturnType().getSimpleName() + " terug"));
                        }
                    }
                }
            });
}
