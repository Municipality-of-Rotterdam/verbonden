document.addEventListener("DOMContentLoaded", () => {
    const input = document.querySelector("[data-selected-files='gekozenBijlagen']");
    const lijst = document.getElementById("gekozenBijlagen");
    if (!input || !lijst) {
        return;
    }

    const bestanden = () => Array.from(input.files || []);
    const grootte = aantal => {
        if (aantal < 1024) {
            return `${aantal} bytes`;
        }
        const eenheden = ["KB", "MB", "GB"];
        let waarde = aantal;
        let eenheid = -1;
        do {
            waarde /= 1024;
            eenheid++;
        } while (waarde >= 1024 && eenheid < eenheden.length - 1);
        return `${waarde.toLocaleString("nl-NL", {maximumFractionDigits: 1})} ${eenheden[eenheid]}`;
    };

    const bijwerken = () => {
        lijst.replaceChildren();
        const selectie = bestanden();
        if (selectie.length === 0) {
            const leeg = document.createElement("li");
            leeg.textContent = "Nog geen bestanden gekozen.";
            lijst.append(leeg);
            return;
        }

        selectie.forEach((bestand, index) => {
            const item = document.createElement("li");
            const naam = document.createElement("span");
            naam.textContent = `${bestand.name} (${grootte(bestand.size)})`;

            const verwijderen = document.createElement("button");
            verwijderen.type = "button";
            verwijderen.className = "utrecht-button utrecht-button--secondary-action";
            verwijderen.textContent = "Verwijderen";
            verwijderen.setAttribute("aria-label", `Verwijder ${bestand.name}`);
            verwijderen.dataset.removeFile = String(index);

            item.className = "d-flex align-items-center gap-2 mb-2";
            item.append(naam, verwijderen);
            lijst.append(item);
        });
    };

    lijst.addEventListener("click", event => {
        const knop = event.target.closest("[data-remove-file]");
        if (!knop) {
            return;
        }

        const index = Number(knop.dataset.removeFile);
        try {
            const nieuweSelectie = new DataTransfer();
            bestanden().forEach((bestand, huidig) => {
                if (huidig !== index) {
                    nieuweSelectie.items.add(bestand);
                }
            });
            input.files = nieuweSelectie.files;
        } catch {
            input.value = "";
        }
        bijwerken();
    });

    input.addEventListener("change", bijwerken);
    bijwerken();
});
