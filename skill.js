
const API = "http://localhost:8080/api";
const CURRENT_USER_ID = Number(
    new URLSearchParams(window.location.search).get("userId") || 2
); // Demo user: Riya

const panels = document.querySelectorAll(".skill-panels .panel");
const studentGrid = document.querySelector(".student-grid");

// ---------- Helper functions ----------

async function apiRequest(url, options = {}) {
    const response = await fetch(url, {
        ...options,
        headers: {
            "Content-Type": "application/json",
            ...(options.headers || {})
        }
    });

    const text = await response.text();
    let data = {};

    try {
        data = text ? JSON.parse(text) : {};
    } catch {
        throw new Error("The server returned an invalid response.");
    }

    if (!response.ok || data.success === false) {
        throw new Error(data.message || data.error || `Request failed (${response.status})`);
    }

    return data;
}

function showMessage(message) {
    alert(message);
}

function makeTag(text, className) {
    const tag = document.createElement("span");
    tag.className = className;
    tag.textContent = text;
    return tag;
}

function makeButton(text, onClick, className = "") {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = text;
    if (className) button.className = className;
    button.addEventListener("click", onClick);
    return button;
}

// ---------- Load skills from MySQL ----------

async function loadSkills() {
    try {
        const skills = await apiRequest(`${API}/skills`);

        // Show this user's actual saved skills in both panels.
        panels.forEach((panel, index) => {
            const type = index === 0 ? "Can Teach" : "Want to Learn";
            const tagsContainer = panel.querySelector(".tags");

            tagsContainer.replaceChildren();

            skills
                .filter(skill =>
                    Number(skill.user_id) === CURRENT_USER_ID &&
                    skill.skill_type === type
                )
                .forEach(skill => {
                    tagsContainer.appendChild(
                        makeTag(skill.skill_name, "tag")
                    );
                });

            if (tagsContainer.children.length === 0) {
                const message = document.createElement("span");
                message.textContent = "No skills added yet.";
                message.className = "skill-empty-message";
                tagsContainer.appendChild(message);
            }
        });

        // Build student cards using actual skills from the database.
        studentGrid.replaceChildren();

        const teachableSkills = skills.filter(
    skill =>
        skill.skill_type === "Can Teach" &&
        [1, 2].includes(Number(skill.user_id))
);
        if (teachableSkills.length === 0) {
            studentGrid.textContent = "No students have published skills yet.";
            return;
        }

        teachableSkills.forEach(skill => {
            const card = document.createElement("div");
            card.className = "student";

            const top = document.createElement("div");
            top.className = "student-top";

            const avatar = document.createElement("div");
            avatar.className = "avatar";
            avatar.textContent = "👤";

            const details = document.createElement("div");

            const name = document.createElement("div");
            name.className = "student-name";
            const studentNames = {
    1: "Aarav Shah",
    2: "Riya Patel"
};

name.textContent = studentNames[skill.user_id] || "CampusSwap Student";

            const department = document.createElement("div");
            department.className = "department";
            department.textContent =
                Number(skill.user_id) === CURRENT_USER_ID
                    ? "Your profile"
                    : "CampusSwap student";

            details.append(name, department);
            top.append(avatar, details);

            const heading = document.createElement("h3");
            heading.textContent = "Can teach";

            const skillList = document.createElement("div");
            skillList.className = "student-skills";
            skillList.appendChild(
                makeTag(skill.skill_name, "student-skill")
            );

            card.append(top, heading, skillList);

            if (Number(skill.user_id) === CURRENT_USER_ID) {
                const ownLabel = document.createElement("p");
                ownLabel.textContent = "Your skill";
                card.appendChild(ownLabel);
            } else {
                const requestButton = makeButton(
                    "Send Skill Request",
                    () => sendSkillRequest(skill.skill_id),
                    "connect"
                );
                card.appendChild(requestButton);
            }

            studentGrid.appendChild(card);
        });

    } catch (error) {
        console.error("Loading skills failed:", error);
        showMessage(
            "Could not load skills. Check that Spring Boot is running and open the browser console for details."
        );
    }
}

// ---------- Add a skill to the database ----------

panels.forEach((panel, index) => {
    const input = panel.querySelector("input");
    const button = panel.querySelector(".add");

    button.addEventListener("click", async () => {
        const skillName = input.value.trim();

        if (!skillName) {
            showMessage("Please enter a skill first.");
            input.focus();
            return;
        }

        const skillType = index === 0 ? "Can Teach" : "Want to Learn";

        button.disabled = true;

        try {
            await apiRequest(`${API}/skills`, {
                method: "POST",
                body: JSON.stringify({
                    skillName,
                    skillType,
                    userId: CURRENT_USER_ID,
                    description: ""
                })
            });

            input.value = "";
            await loadSkills();
            showMessage(`"${skillName}" saved successfully!`);

        } catch (error) {
            console.error("Adding skill failed:", error);
            showMessage("Could not save the skill: " + error.message);
        } finally {
            button.disabled = false;
        }
    });

    input.addEventListener("keydown", event => {
        if (event.key === "Enter") {
            event.preventDefault();
            button.click();
        }
    });
});

// ---------- Send a skill request ----------

async function sendSkillRequest(skillId) {
    if (!confirm("Send a request to learn this skill?")) return;

    try {
        const result = await apiRequest(`${API}/skill-requests`, {
            method: "POST",
            body: JSON.stringify({
                skillId: Number(skillId),
                requesterId: CURRENT_USER_ID
            })
        });

        showMessage(result.message || "Skill request sent!");
        await loadRequests();

    } catch (error) {
        console.error("Sending skill request failed:", error);
        showMessage("Could not send request: " + error.message);
    }
}

// ---------- Add request-management area ----------

function createRequestSection(title, id) {
    let section = document.getElementById(id);
    if (section) return section;

    section = document.createElement("section");
    section.id = id;
    section.className = "students";
    section.style.marginTop = "32px";

    const heading = document.createElement("h2");
    heading.textContent = title;

    const list = document.createElement("div");
    list.className = "student-grid";
    list.dataset.requestList = "true";

    section.append(heading, list);

    const publishSection = document.querySelector(".publish");
    publishSection.parentNode.insertBefore(section, publishSection);

    return section;
}

function displayRequest(list, request, incoming) {
    const card = document.createElement("div");
    card.className = "student";

    const title = document.createElement("h3");
    title.textContent = request.skill_name || `Skill #${request.skill_id}`;

    const person = document.createElement("p");
    const studentNames = {
    1: "Aarav Shah",
    2: "Riya Patel"
};

person.textContent = incoming
    ? `Requested by ${studentNames[request.requester_id] || "CampusSwap Student"}`
    : `Skill owner: ${studentNames[request.skill_owner_id] || "CampusSwap Student"}`;

    const status = document.createElement("p");
    status.textContent = `Status: ${request.status}`;

    card.append(title, person, status);

    if (incoming && request.status === "Pending") {
        card.append(
            makeButton("Accept", () =>
                updateSkillRequest(request.request_id, "Accepted"),
            "connect"),
            makeButton("Decline", () =>
                updateSkillRequest(request.request_id, "Declined"),
            "connect")
        );
    }

    list.appendChild(card);
}

async function loadRequests() {
    const incomingSection = createRequestSection(
        "Incoming Skill Requests",
        "incoming-skill-requests"
    );

    const outgoingSection = createRequestSection(
        "My Skill Requests",
        "outgoing-skill-requests"
    );

    const incomingList = incomingSection.querySelector("[data-request-list]");
    const outgoingList = outgoingSection.querySelector("[data-request-list]");

    try {
        const [incoming, outgoing] = await Promise.all([
            apiRequest(`${API}/skill-requests/incoming?userId=${CURRENT_USER_ID}`),
            apiRequest(`${API}/skill-requests/outgoing?userId=${CURRENT_USER_ID}`)
        ]);

        incomingList.replaceChildren();
        outgoingList.replaceChildren();

        if (!Array.isArray(incoming) || incoming.length === 0) {
            incomingList.textContent = "No incoming skill requests.";
        } else {
            incoming
    .filter(request =>
        [1, 2].includes(Number(request.requester_id)) &&
        [1, 2].includes(Number(request.skill_owner_id))
    )
    .forEach(request => displayRequest(incomingList, request, true));
        }

        if (!Array.isArray(outgoing) || outgoing.length === 0) {
            outgoingList.textContent = "You have not sent any skill requests yet.";
        } else {
            outgoing
    .filter(request =>
        [1, 2].includes(Number(request.requester_id)) &&
        [1, 2].includes(Number(request.skill_owner_id))
    )
    .forEach(request => displayRequest(outgoingList, request, false));
        }

    } catch (error) {
        console.error("Loading skill requests failed:", error);
        incomingList.textContent =
            "Could not load requests. Check the browser console.";
        outgoingList.textContent =
            "Could not load requests. Check the browser console.";
    }
}

// ---------- Accept or decline a request ----------

async function updateSkillRequest(requestId, status) {
    const action = status.toLowerCase();

    if (!confirm(`${action.charAt(0).toUpperCase() + action.slice(1)} this request?`)) {
        return;
    }

    try {
        const result = await apiRequest(
            `${API}/skill-requests/${requestId}/status`,
            {
                method: "PUT",
                body: JSON.stringify({
                    userId: CURRENT_USER_ID,
                    status
                })
            }
        );

        showMessage(result.message || `Request ${action}ed.`);
        await loadRequests();

    } catch (error) {
        console.error("Updating skill request failed:", error);
        showMessage("Could not update request: " + error.message);
    }
}

// ---------- Publish profile ----------

document.querySelector(".publish-button").addEventListener("click", async () => {
    try {
        const skills = await apiRequest(`${API}/skills`);
        const mySkills = skills.filter(
            skill =>
                Number(skill.user_id) === CURRENT_USER_ID &&
                skill.skill_type === "Can Teach"
        );

        if (mySkills.length === 0) {
            showMessage("Add at least one skill under 'Skills I Have' before publishing.");
            return;
        }

        showMessage(
            `Your profile has ${mySkills.length} teaching skill(s) saved in the database!`
        );

    } catch (error) {
        console.error("Publishing profile check failed:", error);
        showMessage("Could not verify your profile: " + error.message);
    }
});

// ---------- Start ----------

loadSkills();
loadRequests();

/* Preserve the selected demo user while navigating */
document.querySelectorAll(".navbar nav a").forEach(link => {
    const url = new URL(link.href, window.location.href);
    const userId = new URLSearchParams(window.location.search).get("userId");

    if (userId === "1" || userId === "2") {
        url.searchParams.set("userId", userId);
        link.href = url.href;
    }
});
