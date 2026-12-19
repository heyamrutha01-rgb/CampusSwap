
console.log("CampusSwap loaded successfully.");

const API_URL = "http://localhost:8080/api/resources";
const REQUEST_API_URL = "http://localhost:8080/api/requests";


const REQUESTER_ID = window.CAMPUS_SWAP_USER_ID ||
    Number(new URLSearchParams(window.location.search).get("userId")) ||
    Number(sessionStorage.getItem("campusSwapUserId")) ||
    2;


const resourceGrid = document.getElementById("resourceGrid");
const searchInput = document.getElementById("resourceSearch");
const searchButton = document.getElementById("searchButton");

let allResources = [];

function renderResources(resources) {
    resourceGrid.replaceChildren();

    if (resources.length === 0) {
        const message = document.createElement("p");
        message.textContent = "No resources found.";
        resourceGrid.appendChild(message);
        return;
    }

    resources.forEach((resource) => {
        const card = document.createElement("div");
        card.className = "resource-card";

        const emoji = document.createElement("div");
        emoji.className = "emoji";

        const icons = {
            Academic: "📚",
            Personal: "🎒",
            Hostel: "🏠"
        };

        emoji.textContent = icons[resource.category] || "📦";

        const title = document.createElement("h3");
        title.textContent = resource.resource_name;

        const details = document.createElement("p");
        details.textContent =
            `${resource.category || "Other"} • ` +
            `${resource.condition_status || "Condition not specified"}`;

        const status = document.createElement("p");
        status.textContent =
            `Availability: ${resource.availability || resource.status || "Unknown"}`;

        const description = document.createElement("p");
        description.textContent =
            resource.description || "No description available.";

        // Keep the existing View Resource button.
        const viewButton = document.createElement("button");
        viewButton.textContent = "View Resource";

        viewButton.addEventListener("click", () => {
            alert(
                `${resource.resource_name}\n\n` +
                `Category: ${resource.category || "Other"}\n` +
                `Condition: ${resource.condition_status || "Not specified"}\n` +
                `Availability: ${resource.availability || "Not specified"}\n` +
                `Description: ${resource.description || "No description"}`
            );
        });

        // Add the new Request Resource button.
        const requestButton = document.createElement("button");
        requestButton.textContent = "Request Resource";
        requestButton.style.marginLeft = "8px";

        const ownerId = Number(resource.user_id);
        const isOwnResource = ownerId === REQUESTER_ID;
        const isAvailable =
            String(resource.availability || "").toLowerCase() === "available";

        if (isOwnResource) {
            requestButton.textContent = "Your Resource";
            requestButton.disabled = true;
        } else if (!isAvailable) {
            requestButton.disabled = true;
        }

        requestButton.addEventListener("click", async () => {
            if (!resource.resource_id) {
                alert("Resource ID is missing. Please check the API response.");
                return;
            }

            requestButton.disabled = true;
            requestButton.textContent = "Sending...";

            try {
                const response = await fetch(REQUEST_API_URL, {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify({
                        resourceId: Number(resource.resource_id),
                        requesterId: REQUESTER_ID
                    })
                });

                const result = await response.json();

                if (!response.ok) {
                    throw new Error(
                        result.message || result.error ||
                        "Could not send the request."
                    );
                }

                requestButton.textContent = "Request Sent";
                alert(
                    `Request sent successfully for ${resource.resource_name}!\n` +
                    "Status: Pending\n\n" +
                    "You can check it in My Requests."
                );

            } catch (error) {
                console.error("Request failed:", error);

                alert(
                    "Could not send the request.\n\n" +
                    error.message +
                    "\n\nCheck that the backend is running."
                );

                requestButton.disabled = false;
                requestButton.textContent = "Request Resource";
            }
        });

        card.append(
            emoji,
            title,
            details,
            status,
            description,
            viewButton,
            requestButton
        );

        resourceGrid.appendChild(card);
    });
}

function searchResources() {
    const query = searchInput.value.trim().toLowerCase();

    const filtered = allResources.filter((resource) => {
        const searchableText = [
            resource.resource_name,
            resource.category,
            resource.description,
            resource.condition_status,
            resource.availability,
            resource.status
        ].join(" ").toLowerCase();

        return searchableText.includes(query);
    });

    renderResources(filtered);
}

async function loadResources() {
    resourceGrid.textContent = "Loading resources...";

    try {
        const response = await fetch(API_URL);

        if (!response.ok) {
            throw new Error(`Server returned ${response.status}`);
        }

        allResources = await response.json();
        renderResources(allResources);

    } catch (error) {
        console.error("Unable to load resources:", error);

        resourceGrid.textContent =
            "Could not load resources. Check that the Java API is running.";
    }
}

searchButton.addEventListener("click", searchResources);
searchInput.addEventListener("input", searchResources);

loadResources();
