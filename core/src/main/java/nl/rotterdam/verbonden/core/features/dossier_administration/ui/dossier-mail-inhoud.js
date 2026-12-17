// Toont de inhoud van de e-mail zoals hij verstuurd is, in een iframe dat precies zo hoog is als die inhoud. Het
// iframe heeft sandbox="allow-same-origin" zonder allow-scripts: deze pagina kan de inhoud opmaken en meten, de
// inhoud zelf kan geen scripts uitvoeren.
(() => {
    // Een srcdoc-iframe krijgt de Content Security Policy van de beheerpagina, en die negeert de style-attributen
    // in de HTML. Mail-HTML is juist inline opgemaakt, omdat mailprogramma's geen stylesheets ondersteunen. Opmaak
    // die via de CSSOM wordt gezet, valt niet onder die regel; externe bronnen in de CSS blijven wel geblokkeerd.
    const pasOpmaakToe = document => {
        document.querySelectorAll("[style]").forEach(element => {
            element.style.cssText = element.getAttribute("style");
        });
    };

    const pasHoogteAan = iframe => {
        const document = iframe.contentDocument;
        if (!document || !document.documentElement) {
            return;
        }
        // Het iframe is altijd zo hoog als de inhoud; een afrondingsverschil mag geen scrollbalk geven
        document.documentElement.style.overflow = "hidden";
        const rand = iframe.offsetHeight - iframe.clientHeight;
        // scrollHeight is nooit kleiner dan het iframe zelf: meet daarom met een iframe zonder hoogte
        iframe.style.blockSize = `${rand}px`;
        const hoogte = Math.max(document.documentElement.scrollHeight,
            Math.ceil(document.documentElement.getBoundingClientRect().height));
        iframe.style.blockSize = `${hoogte + rand}px`;
    };

    const volg = iframe => {
        if (!iframe.contentDocument) {
            return;
        }
        pasOpmaakToe(iframe.contentDocument);
        pasHoogteAan(iframe);
        // Afbeeldingen en een andere breedte van het venster veranderen de hoogte van de inhoud
        if (window.ResizeObserver && iframe.contentDocument.body) {
            new ResizeObserver(() => pasHoogteAan(iframe)).observe(iframe.contentDocument.body);
        }
    };

    document.addEventListener("DOMContentLoaded", () => {
        document.querySelectorAll("iframe.dossier-mail-inhoud").forEach(iframe => {
            iframe.addEventListener("load", () => volg(iframe));
            if (iframe.contentDocument && iframe.contentDocument.readyState === "complete") {
                volg(iframe);
            }
        });
    });
})();
