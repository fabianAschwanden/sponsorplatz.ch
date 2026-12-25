(() => {
    const ziel = {
        "#datenschutzerklaerung": "/datenschutz",
        "#impressum": "/impressum"
    }[window.location.hash];

    if (ziel) {
        window.location.replace(ziel);
    }
})();
