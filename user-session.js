(function () {
    const params = new URLSearchParams(window.location.search);
    const urlUserId = params.get("userId");

    let userId = urlUserId;

    if (userId !== "1" && userId !== "2") {
        userId = sessionStorage.getItem("campusSwapUserId") || "2";
    }

    sessionStorage.setItem("campusSwapUserId", userId);

    // Make the selected user available to other JavaScript files.
    window.CAMPUS_SWAP_USER_ID = Number(userId);

    // Keep the same user ID when navigating between pages.
    document.querySelectorAll(".navbar nav a").forEach(link => {
        const target = new URL(link.href, window.location.href);

        if (target.origin === window.location.origin) {
            target.searchParams.set("userId", userId);
            link.href = target.href;
        }
    });
})();