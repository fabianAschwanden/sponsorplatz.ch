(() => {
    const aktiveNavigationSichtbarMachen = () => {
        const navigation = document.querySelector(".dash-nav");
        const aktiv = navigation?.querySelector(".dash-nav-item.aktiv");
        if (!navigation || !aktiv || !window.matchMedia("(max-width: 720px)").matches) return;

        const navigationRand = navigation.getBoundingClientRect();
        const aktivRand = aktiv.getBoundingClientRect();
        if (aktivRand.left < navigationRand.left || aktivRand.right > navigationRand.right) {
            aktiv.scrollIntoView({ block: "nearest", inline: "nearest" });
        }
    };

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", aktiveNavigationSichtbarMachen, { once: true });
    } else {
        aktiveNavigationSichtbarMachen();
    }
})();
