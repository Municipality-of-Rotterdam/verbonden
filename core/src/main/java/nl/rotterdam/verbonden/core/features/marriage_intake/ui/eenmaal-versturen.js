// Voorkomt dat een formulier met data-eenmaal-versturen twee keer wordt verstuurd, bijvoorbeeld als de burger
// ongeduldig nog een paar keer op de knop klikt. Na de eerste verzending worden verdere verzendingen
// tegengehouden en worden de verzendknoppen uitgeschakeld. Het uitschakelen gebeurt na de submit-event, zodat de
// aangeklikte knop nog meegaat in het verzoek (Wicket herkent daaraan welke knop is gekozen).
document.addEventListener('submit', function (event) {
    const formulier = event.target;
    if (!formulier.hasAttribute('data-eenmaal-versturen')) {
        return;
    }
    if (formulier.dataset.verstuurd) {
        event.preventDefault();
        return;
    }
    formulier.dataset.verstuurd = 'true';
    setTimeout(function () {
        formulier.querySelectorAll('button[type="submit"]:not(:disabled), input[type="submit"]:not(:disabled)')
            .forEach(function (knop) {
                knop.disabled = true;
                knop.dataset.uitgeschakeldNaVersturen = 'true';
            });
    }, 0);
});

// Komt de burger met de terugknop terug op een pagina uit de cache van de browser, dan moet het formulier weer
// werken.
window.addEventListener('pageshow', function (event) {
    if (!event.persisted) {
        return;
    }
    document.querySelectorAll('form[data-eenmaal-versturen]').forEach(function (formulier) {
        delete formulier.dataset.verstuurd;
        // Alleen de knoppen die dit script uitschakelde; een knop die de server uitschakelde, blijft uit.
        formulier.querySelectorAll('[data-uitgeschakeld-na-versturen]').forEach(function (knop) {
            knop.disabled = false;
            delete knop.dataset.uitgeschakeldNaVersturen;
        });
    });
});
