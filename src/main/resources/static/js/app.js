const state = {
    token: sessionStorage.getItem("coworkhub_token") || null,
    user: null,
    sedes: [],
    salas: [],
    equipamientos: [],
    servicios: [],
    planes: [],
    miembros: [],
    reservas: []
};

const $ = (id) => document.getElementById(id);

function showToast(message, type = "success") {
    const container = $("toast-container");
    const el = document.createElement("div");
    el.className = `toast toast-${type}`;
    el.textContent = message;
    container.appendChild(el);
    setTimeout(() => el.remove(), 4500);
}

async function api(path, options = {}) {
    const headers = { ...(options.headers || {}) };
    if (options.body && !headers["Content-Type"]) {
        headers["Content-Type"] = "application/json";
    }
    if (state.token) {
        headers["Authorization"] = `Bearer ${state.token}`;
    }
    const resp = await fetch(path, { ...options, headers });
    if (resp.status === 204) {
        return null;
    }
    const text = await resp.text();
    let data = null;
    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = null;
    }
    if (!resp.ok) {
        if (resp.status === 401 && state.token && path !== "/auth/login") {
            logout();
        }
        const msg = data && data.error
            ? `[${data.codigo || resp.status}] ${data.error}`
            : `Error HTTP ${resp.status}`;
        throw new Error(msg);
    }
    return data;
}

function isAdmin() {
    return state.user && state.user.rol === "ADMIN";
}

function isStaff() {
    return state.user && (state.user.rol === "ADMIN" || state.user.rol === "RECEPTIONIST");
}

function todayIso(dateObj) {
    return dateObj.toISOString().slice(0, 10);
}

async function loadClock() {
    try {
        const info = await api("/actuator/info");
        if (info && info.ahora) {
            const fecha = info.fecha || info.ahora.slice(0, 10);
            $("clock-badge").textContent = `Reloj sistema: ${info.ahora.replace("T", " ").slice(0, 16)}`;
            if (!$("avail-fecha").value) $("avail-fecha").value = fecha;
            if (!$("booking-date").value) {
                const tomorrow = new Date(fecha + "T00:00:00");
                tomorrow.setDate(tomorrow.getDate() + 1);
                $("booking-date").value = todayIso(tomorrow);
            }
            const ym = fecha.slice(0, 7);
            if (!$("my-usage-month").value) $("my-usage-month").value = ym;
            if (!$("staff-usage-month").value) $("staff-usage-month").value = ym;
        }
    } catch {
        $("clock-badge").textContent = "Reloj: no disponible";
    }
}

function applyRoleVisibility() {
    document.querySelectorAll(".admin-only").forEach((el) => {
        el.classList.toggle("hidden", !isAdmin());
    });
    document.querySelectorAll(".staff-only").forEach((el) => {
        el.classList.toggle("hidden", !isStaff());
    });
    $("booking-member-wrap").classList.toggle("hidden", !isStaff());
    $("my-usage-card").classList.toggle("hidden", !(state.user && state.user.miembroId));
    $("tab-miembros-btn").textContent = isStaff() ? "Miembros y Consumo" : "Mi Consumo";
}

async function enterApp() {
    $("login-view").classList.add("hidden");
    $("app-view").classList.remove("hidden");
    $("user-badge").classList.remove("hidden");
    $("user-info").textContent = `${state.user.usuario} (${state.user.rol})`;
    applyRoleVisibility();
    await loadAllData();
}

function logout() {
    state.token = null;
    state.user = null;
    sessionStorage.removeItem("coworkhub_token");
    $("app-view").classList.add("hidden");
    $("user-badge").classList.add("hidden");
    $("login-view").classList.remove("hidden");
}

async function loadAllData() {
    try {
        await Promise.all([
            loadSedes(),
            loadEquipamientos(),
            loadServicios(),
            loadPlanes(),
            loadSalas()
        ]);
        if (isStaff()) {
            await loadMiembros();
        } else if (state.user.miembroId) {
            await loadMyUsage();
        }
        await loadReservas();
    } catch (err) {
        showToast(err.message, "error");
    }
}

// --- Catalogs ---
async function loadSedes() {
    state.sedes = await api("/api/sedes");
    const selectOpts = state.sedes.map((s) => `<option value="${s.id}">${escapeHtml(s.nombre)} (${escapeHtml(s.ciudad)})</option>`).join("");
    $("avail-sede").innerHTML = selectOpts;
    $("sala-sede").innerHTML = selectOpts;
    $("sedes-tbody").innerHTML = state.sedes.map((s) => `
        <tr>
            <td>${s.id}</td>
            <td>${escapeHtml(s.nombre)}</td>
            <td>${escapeHtml(s.ciudad)}</td>
            <td>${escapeHtml(s.direccion)}</td>
            <td>${s.horaApertura.slice(0, 5)} - ${s.horaCierre.slice(0, 5)}</td>
            <td class="admin-only ${isAdmin() ? "" : "hidden"}">
                <button class="btn btn-outline btn-sm" onclick="editSede(${s.id})">Editar</button>
                <button class="btn btn-danger btn-sm" onclick="deleteSede(${s.id})">Eliminar</button>
            </td>
        </tr>`).join("");
}

async function loadEquipamientos() {
    state.equipamientos = await api("/api/equipamientos");
    $("avail-equip-list").innerHTML = state.equipamientos.map((e) => `
        <label class="checkbox-chip">
            <input type="checkbox" name="avail-equip" value="${e.id}"> ${escapeHtml(e.nombre)}
        </label>`).join("");
    $("sala-equip-checkboxes").innerHTML = state.equipamientos.map((e) => `
        <label class="checkbox-chip">
            <input type="checkbox" name="sala-equip" value="${e.id}"> ${escapeHtml(e.nombre)}
        </label>`).join("");
    $("equip-tbody").innerHTML = state.equipamientos.map((e) => `
        <tr>
            <td>${e.id}</td>
            <td>${escapeHtml(e.nombre)}</td>
            <td class="admin-only ${isAdmin() ? "" : "hidden"}">
                <button class="btn btn-outline btn-sm" onclick="editEquip(${e.id})">Editar</button>
                <button class="btn btn-danger btn-sm" onclick="deleteEquip(${e.id})">Eliminar</button>
            </td>
        </tr>`).join("");
}

async function loadServicios() {
    state.servicios = await api("/api/servicios-adicionales");
    $("svc-tbody").innerHTML = state.servicios.map((s) => `
        <tr>
            <td>${s.id}</td>
            <td>${escapeHtml(s.nombre)}</td>
            <td>$${Number(s.precioUnitario).toFixed(2)}</td>
            <td class="admin-only ${isAdmin() ? "" : "hidden"}">
                <button class="btn btn-outline btn-sm" onclick="editSvc(${s.id})">Editar</button>
                <button class="btn btn-danger btn-sm" onclick="deleteSvc(${s.id})">Eliminar</button>
            </td>
        </tr>`).join("");
}

async function loadPlanes() {
    state.planes = await api("/api/planes");
    $("member-plan").innerHTML = state.planes.map((p) => `<option value="${p.id}">${escapeHtml(p.nombre)} (${p.horasIncluidas}h/mes)</option>`).join("");
    $("plan-tbody").innerHTML = state.planes.map((p) => `
        <tr>
            <td>${p.id}</td>
            <td>${escapeHtml(p.nombre)}</td>
            <td>${p.horasIncluidas} h</td>
            <td>${(Number(p.descuentoExcedente) * 100).toFixed(0)}% (${p.descuentoExcedente})</td>
            <td>${p.maxReservasActivas}</td>
            <td class="admin-only ${isAdmin() ? "" : "hidden"}">
                <button class="btn btn-outline btn-sm" onclick="editPlan(${p.id})">Editar</button>
                <button class="btn btn-danger btn-sm" onclick="deletePlan(${p.id})">Eliminar</button>
            </td>
        </tr>`).join("");
}

async function loadSalas() {
    state.salas = await api("/api/salas");
    const roomOpts = state.salas.map((r) => `<option value="${r.id}">${escapeHtml(r.nombre)} — ${escapeHtml(r.sedeNombre)} (cap ${r.capacidad})</option>`).join("");
    $("booking-room").innerHTML = roomOpts;
    $("filter-booking-room").innerHTML = `<option value="">Todas</option>` + roomOpts;
    $("salas-tbody").innerHTML = state.salas.map((r) => `
        <tr>
            <td>${r.id}</td>
            <td>${escapeHtml(r.nombre)}</td>
            <td>${escapeHtml(r.sedeNombre)}</td>
            <td>${r.tipo}</td>
            <td>${r.capacidad}</td>
            <td>$${Number(r.tarifaHora).toFixed(2)}</td>
            <td><span class="pill ${r.activa ? "pill-ACTIVE" : "pill-SUSPENDED"}">${r.activa ? "Activa" : "Inactiva"}</span></td>
            <td>${r.equipamientos.map((e) => escapeHtml(e.nombre)).join(", ") || "-"}</td>
            <td class="admin-only ${isAdmin() ? "" : "hidden"}">
                <button class="btn btn-outline btn-sm" onclick="editSala(${r.id})">Editar</button>
                <button class="btn btn-danger btn-sm" onclick="deleteSala(${r.id})">Eliminar</button>
            </td>
        </tr>`).join("");
}

// --- Members ---
async function loadMiembros() {
    const params = new URLSearchParams();
    const nombre = $("filter-member-name").value.trim();
    const estado = $("filter-member-status").value;
    if (nombre) params.set("nombre", nombre);
    if (estado) params.set("estado", estado);
    const qs = params.toString() ? `?${params}` : "";
    state.miembros = await api(`/api/miembros${qs}`);
    const memberOpts = state.miembros.map((m) => `<option value="${m.id}">${escapeHtml(m.nombre)} (${m.estado})</option>`).join("");
    $("booking-member").innerHTML = memberOpts;
    $("filter-booking-member").innerHTML = `<option value="">Todos</option>` + memberOpts;

    $("members-tbody").innerHTML = state.miembros.map((m) => `
        <tr>
            <td>${m.id}</td>
            <td>${escapeHtml(m.nombre)}</td>
            <td>${escapeHtml(m.documento)}</td>
            <td>${escapeHtml(m.planNombre)}</td>
            <td>${escapeHtml(m.usuario || "(sin cuenta)")}</td>
            <td><span class="pill pill-${m.estado}">${m.estado}</span></td>
            <td class="row-inline">
                <button class="btn btn-outline btn-sm" onclick="viewMemberUsage(${m.id})">Consumo</button>
                <button class="btn btn-outline btn-sm" onclick="editMember(${m.id})">Editar</button>
                ${m.estado === "ACTIVE"
                    ? `<button class="btn btn-warning btn-sm" onclick="toggleMemberStatus(${m.id}, 'suspender')">Suspender</button>`
                    : `<button class="btn btn-success btn-sm" onclick="toggleMemberStatus(${m.id}, 'activar')">Activar</button>`}
                ${isStaff() ? `<button class="btn btn-danger btn-sm" onclick="deleteMember(${m.id})">Eliminar</button>` : ""}
            </td>
        </tr>`).join("");
}

function renderUsageCard(targetEl, usage, label) {
    const incl = Number(usage.horasIncluidas);
    const used = Number(usage.horasUsadas);
    const pct = incl > 0 ? Math.min(100, Math.round((used / incl) * 100)) : (used > 0 ? 100 : 0);
    targetEl.innerHTML = `
        <div class="room-card">
            <strong>${escapeHtml(label)} — Mes ${usage.mes}</strong>
            <div class="progress-bar"><div class="progress-fill" style="width:${pct}%"></div></div>
            <div class="row-between">
                <span>Incluidas: <b>${usage.horasIncluidas} h</b></span>
                <span>Usadas: <b>${usage.horasUsadas} h</b></span>
                <span>Restantes: <b>${usage.horasRestantes} h</b></span>
                <span>Excedentes: <b>${usage.horasExcedentes} h</b></span>
            </div>
        </div>`;
}

async function loadMyUsage() {
    if (!state.user?.miembroId) return;
    const mes = $("my-usage-month").value;
    const qs = mes ? `?mes=${encodeURIComponent(mes)}` : "";
    const usage = await api(`/api/miembros/${state.user.miembroId}/consumo${qs}`);
    renderUsageCard($("my-usage-body"), usage, state.user.nombreMiembro || state.user.usuario);
}

window.viewMemberUsage = async function (id) {
    try {
        const member = state.miembros.find((m) => m.id === id);
        const nombre = member ? member.nombre : "Miembro";
        const mes = $("staff-usage-month").value;
        const qs = mes ? `?mes=${encodeURIComponent(mes)}` : "";
        const usage = await api(`/api/miembros/${id}/consumo${qs}`);
        renderUsageCard($("staff-usage-result"), usage, nombre);
    } catch (err) {
        showToast(err.message, "error");
    }
};

// --- Availability & Bookings ---
async function searchAvailability(e) {
    if (e) e.preventDefault();
    try {
        const params = new URLSearchParams({
            sedeId: $("avail-sede").value,
            fecha: $("avail-fecha").value,
            horaInicio: $("avail-inicio").value,
            horaFin: $("avail-fin").value
        });
        const cap = $("avail-cap").value;
        if (cap) params.set("capacidadMinima", cap);
        document.querySelectorAll('input[name="avail-equip"]:checked').forEach((cb) => {
            params.append("equipamientoIds", cb.value);
        });
        const rooms = await api(`/api/disponibilidad?${params}`);
        if (!rooms.length) {
            $("avail-results").innerHTML = `<p class="muted">No hay salas disponibles con los criterios indicados.</p>`;
            return;
        }
        $("avail-results").innerHTML = rooms.map((r) => `
            <div class="room-card">
                <div>
                    <div class="row-between">
                        <strong>${escapeHtml(r.nombre)}</strong>
                        <span class="pill pill-CONFIRMED">${r.tipo}</span>
                    </div>
                    <p class="muted">${escapeHtml(r.sedeNombre)} · Capacidad: ${r.capacidad} · $${Number(r.tarifaHora).toFixed(2)}/h</p>
                    <p class="muted">Equipamiento: ${r.equipamientos.map((e) => escapeHtml(e.nombre)).join(", ") || "Ninguno"}</p>
                </div>
                <button class="btn btn-primary btn-sm" onclick="prefillBooking(${r.id})">Reservar esta sala</button>
            </div>`).join("");
    } catch (err) {
        showToast(err.message, "error");
    }
}

window.prefillBooking = function (roomId) {
    $("booking-room").value = String(roomId);
    $("booking-date").value = $("avail-fecha").value;
    $("booking-start").value = $("avail-inicio").value;
    $("booking-end").value = $("avail-fin").value;
    document.querySelector('[data-tab="reservas"]').click();
};

function addBookingServiceRow() {
    if (!state.servicios.length) return;
    const row = document.createElement("div");
    row.className = "row-inline booking-svc-row";
    row.innerHTML = `
        <select class="svc-select">
            ${state.servicios.map((s) => `<option value="${s.id}">${escapeHtml(s.nombre)} ($${Number(s.precioUnitario).toFixed(2)})</option>`).join("")}
        </select>
        <input type="number" class="svc-qty" min="1" value="1" style="width:76px">
        <button type="button" class="btn btn-danger btn-sm" onclick="this.parentElement.remove()">Quitar</button>
    `;
    $("booking-services-rows").appendChild(row);
}

async function loadReservas() {
    const params = new URLSearchParams();
    if (isStaff()) {
        const m = $("filter-booking-member").value;
        const s = $("filter-booking-room").value;
        const f = $("filter-booking-date").value;
        const e = $("filter-booking-status").value;
        if (m) params.set("miembroId", m);
        else if (s && f) {
            params.set("salaId", s);
            params.set("fecha", f);
        } else if (e) {
            params.set("estado", e);
        }
    }
    const qs = params.toString() ? `?${params}` : "";
    state.reservas = await api(`/api/reservas${qs}`);
    $("bookings-tbody").innerHTML = state.reservas.map((b) => `
        <tr>
            <td>${b.id}</td>
            <td>${escapeHtml(b.salaNombre)}</td>
            <td>${escapeHtml(b.miembroNombre)}</td>
            <td>${b.inicio.replace("T", " ").slice(0, 16)} → ${b.fin.slice(11, 16)}</td>
            <td><span class="pill pill-${b.estado}">${b.estado}</span></td>
            <td>$${Number(b.costoTotal).toFixed(2)}</td>
            <td class="row-inline">
                <button class="btn btn-outline btn-sm" onclick="showBookingDetail(${b.id})">Detalle</button>
                ${isStaff() && b.estado === "PENDING" ? `<button class="btn btn-success btn-sm" onclick="bookingAction(${b.id}, 'confirmar')">Confirmar</button>` : ""}
                ${isStaff() && b.estado === "CONFIRMED" ? `<button class="btn btn-primary btn-sm" onclick="bookingAction(${b.id}, 'completar')">Completar</button>` : ""}
                ${(b.estado === "PENDING" || b.estado === "CONFIRMED") ? `<button class="btn btn-danger btn-sm" onclick="bookingAction(${b.id}, 'cancelar')">Cancelar</button>` : ""}
            </td>
        </tr>`).join("");
}

window.showBookingDetail = async function (id) {
    try {
        const b = await api(`/api/reservas/${id}`);
        $("detail-booking-id").textContent = b.id;
        $("booking-detail-card").classList.remove("hidden");
        const canEditServices = b.estado === "PENDING";
        const svcOptions = state.servicios.map((s) => `<option value="${s.id}">${escapeHtml(s.nombre)} ($${Number(s.precioUnitario).toFixed(2)})</option>`).join("");
        $("detail-booking-body").innerHTML = `
            <p><b>Sala:</b> ${escapeHtml(b.salaNombre)} · <b>Miembro:</b> ${escapeHtml(b.miembroNombre)} · <b>Estado:</b> <span class="pill pill-${b.estado}">${b.estado}</span></p>
            <p><b>Horario:</b> ${b.inicio.replace("T", " ").slice(0, 16)} a ${b.fin.slice(11, 16)} · <b>Asistentes:</b> ${b.asistentes}</p>
            <p><b>Costo sala:</b> $${Number(b.costoSala).toFixed(2)} · <b>Servicios:</b> $${Number(b.costoServicios).toFixed(2)} · <b>Total:</b> $${Number(b.costoTotal).toFixed(2)} · <b>Cargo cancelación:</b> $${Number(b.cargoCancelacion).toFixed(2)}</p>
            <h4>Servicios en la reserva</h4>
            <ul>
                ${b.servicios.length ? b.servicios.map((item) => `
                    <li>
                        ${escapeHtml(item.nombre)} × ${item.cantidad} ($${Number(item.precioAplicado).toFixed(2)} c/u)
                        ${canEditServices ? `<button class="btn btn-danger btn-sm" onclick="removeBookingService(${b.id}, ${item.servicioId})">Quitar</button>` : ""}
                    </li>`).join("") : "<li class='muted'>Sin servicios adicionales</li>"}
            </ul>
            ${canEditServices ? `
                <form class="form-inline" onsubmit="addBookingService(event, ${b.id})">
                    <label>Agregar servicio
                        <select id="detail-add-svc-id">${svcOptions}</select>
                    </label>
                    <label>Cantidad
                        <input type="number" id="detail-add-svc-qty" min="1" value="1" style="width:80px">
                    </label>
                    <button type="submit" class="btn btn-primary btn-sm">Agregar</button>
                </form>` : ""}
        `;
    } catch (err) {
        showToast(err.message, "error");
    }
};

window.addBookingService = async function (e, bookingId) {
    e.preventDefault();
    try {
        await api(`/api/reservas/${bookingId}/servicios`, {
            method: "POST",
            body: JSON.stringify({
                servicioId: Number($("detail-add-svc-id").value),
                cantidad: Number($("detail-add-svc-qty").value)
            })
        });
        showToast("Servicio agregado a la reserva");
        await showBookingDetail(bookingId);
        await loadReservas();
    } catch (err) {
        showToast(err.message, "error");
    }
};

window.removeBookingService = async function (bookingId, servicioId) {
    try {
        await api(`/api/reservas/${bookingId}/servicios/${servicioId}`, { method: "DELETE" });
        showToast("Servicio eliminado de la reserva");
        await showBookingDetail(bookingId);
        await loadReservas();
    } catch (err) {
        showToast(err.message, "error");
    }
};

window.bookingAction = async function (id, action) {
    try {
        const res = await api(`/api/reservas/${id}/${action}`, { method: "POST" });
        const feeMsg = action === "cancelar" ? ` (Cargo cancelación: $${Number(res.cargoCancelacion).toFixed(2)})` : "";
        showToast(`Reserva #${id} actualizada a ${res.estado}${feeMsg}`);
        await loadReservas();
        if (!$("booking-detail-card").classList.contains("hidden") && $("detail-booking-id").textContent === String(id)) {
            await showBookingDetail(id);
        }
        if (state.user?.miembroId) await loadMyUsage();
    } catch (err) {
        showToast(err.message, "error");
    }
};

// --- CRUD Helpers for Members & Catalogs ---
window.editMember = function (id) {
    const m = state.miembros.find((x) => x.id === id);
    if (!m) return;
    $("member-edit-id").value = m.id;
    $("member-form-title").textContent = `Editar miembro #${m.id}`;
    $("member-doc").value = m.documento;
    $("member-name").value = m.nombre;
    $("member-email").value = m.email;
    $("member-plan").value = String(m.planId);
    $("member-account-fields").classList.add("hidden");
    $("member-username").required = false;
    $("member-password").required = false;
    $("member-cancel-edit").classList.remove("hidden");
};

function resetMemberForm() {
    $("member-form").reset();
    $("member-edit-id").value = "";
    $("member-form-title").textContent = "Registrar miembro";
    $("member-account-fields").classList.remove("hidden");
    $("member-username").required = true;
    $("member-password").required = true;
    $("member-cancel-edit").classList.add("hidden");
}

window.toggleMemberStatus = async function (id, action) {
    try {
        await api(`/api/miembros/${id}/${action}`, { method: "PATCH" });
        showToast(`Miembro #${id} actualizado`);
        await loadMiembros();
    } catch (err) {
        showToast(err.message, "error");
    }
};

window.deleteMember = async function (id) {
    try {
        await api(`/api/miembros/${id}`, { method: "DELETE" });
        showToast(`Miembro #${id} eliminado`);
        await loadMiembros();
    } catch (err) {
        showToast(err.message, "error");
    }
};

window.editSede = function (id) {
    const s = state.sedes.find((x) => x.id === id);
    if (!s) return;
    $("sede-edit-id").value = s.id;
    $("sede-form-title").textContent = `Editar sede #${s.id}`;
    $("sede-nombre").value = s.nombre;
    $("sede-ciudad").value = s.ciudad;
    $("sede-direccion").value = s.direccion;
    $("sede-apertura").value = s.horaApertura.slice(0, 5);
    $("sede-cierre").value = s.horaCierre.slice(0, 5);
    $("sede-cancel-edit").classList.remove("hidden");
};
window.deleteSede = async function (id) {
    try {
        await api(`/api/sedes/${id}`, { method: "DELETE" });
        showToast("Sede eliminada");
        await loadSedes();
    } catch (err) { showToast(err.message, "error"); }
};

window.editSala = function (id) {
    const r = state.salas.find((x) => x.id === id);
    if (!r) return;
    $("sala-edit-id").value = r.id;
    $("sala-form-title").textContent = `Editar sala #${r.id}`;
    $("sala-nombre").value = r.nombre;
    $("sala-tipo").value = r.tipo;
    $("sala-capacidad").value = r.capacidad;
    $("sala-tarifa").value = r.tarifaHora;
    $("sala-sede").value = String(r.sedeId);
    $("sala-activa").checked = r.activa;
    const assigned = new Set(r.equipamientos.map((e) => String(e.id)));
    document.querySelectorAll('input[name="sala-equip"]').forEach((cb) => {
        cb.checked = assigned.has(cb.value);
    });
    $("sala-cancel-edit").classList.remove("hidden");
};
window.deleteSala = async function (id) {
    try {
        await api(`/api/salas/${id}`, { method: "DELETE" });
        showToast("Sala eliminada");
        await loadSalas();
    } catch (err) { showToast(err.message, "error"); }
};

window.editEquip = function (id) {
    const e = state.equipamientos.find((x) => x.id === id);
    if (!e) return;
    $("equip-edit-id").value = e.id;
    $("equip-form-title").textContent = `Editar equipamiento #${e.id}`;
    $("equip-nombre").value = e.nombre;
    $("equip-cancel-edit").classList.remove("hidden");
};
window.deleteEquip = async function (id) {
    try {
        await api(`/api/equipamientos/${id}`, { method: "DELETE" });
        showToast("Equipamiento eliminado");
        await loadEquipamientos();
    } catch (err) { showToast(err.message, "error"); }
};

window.editSvc = function (id) {
    const s = state.servicios.find((x) => x.id === id);
    if (!s) return;
    $("svc-edit-id").value = s.id;
    $("svc-form-title").textContent = `Editar servicio #${s.id}`;
    $("svc-nombre").value = s.nombre;
    $("svc-precio").value = s.precioUnitario;
    $("svc-cancel-edit").classList.remove("hidden");
};
window.deleteSvc = async function (id) {
    try {
        await api(`/api/servicios-adicionales/${id}`, { method: "DELETE" });
        showToast("Servicio eliminado");
        await loadServicios();
    } catch (err) { showToast(err.message, "error"); }
};

window.editPlan = function (id) {
    const p = state.planes.find((x) => x.id === id);
    if (!p) return;
    $("plan-edit-id").value = p.id;
    $("plan-form-title").textContent = `Editar plan #${p.id}`;
    $("plan-nombre").value = p.nombre;
    $("plan-horas").value = p.horasIncluidas;
    $("plan-descuento").value = p.descuentoExcedente;
    $("plan-max").value = p.maxReservasActivas;
    $("plan-cancel-edit").classList.remove("hidden");
};
window.deletePlan = async function (id) {
    try {
        await api(`/api/planes/${id}`, { method: "DELETE" });
        showToast("Plan eliminado");
        await loadPlanes();
    } catch (err) { showToast(err.message, "error"); }
};

function escapeHtml(str) {
    if (str == null) return "";
    return String(str).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;", "'": "&#39;" }[c]));
}

// --- Event Listeners ---
document.addEventListener("DOMContentLoaded", async () => {
    await loadClock();

    document.querySelectorAll(".quick-users .chip").forEach((btn) => {
        btn.addEventListener("click", () => {
            $("login-username").value = btn.dataset.user;
            $("login-password").value = btn.dataset.pass;
        });
    });

    $("login-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const res = await api("/auth/login", {
                method: "POST",
                body: JSON.stringify({
                    usuario: $("login-username").value.trim(),
                    contrasena: $("login-password").value
                })
            });
            state.token = res.token;
            sessionStorage.setItem("coworkhub_token", res.token);
            state.user = await api("/auth/perfil");
            showToast(`Bienvenido, ${state.user.usuario}`);
            await enterApp();
        } catch (err) {
            showToast(err.message, "error");
        }
    });

    $("logout-btn").addEventListener("click", logout);

    document.querySelectorAll("#main-tabs .tab").forEach((tab) => {
        tab.addEventListener("click", () => {
            document.querySelectorAll("#main-tabs .tab").forEach((t) => t.classList.remove("active"));
            document.querySelectorAll(".tab-panel").forEach((p) => p.classList.add("hidden"));
            tab.classList.add("active");
            $(`panel-${tab.dataset.tab}`).classList.remove("hidden");
        });
    });

    document.querySelectorAll(".subtabs .subtab").forEach((sub) => {
        sub.addEventListener("click", () => {
            document.querySelectorAll(".subtabs .subtab").forEach((s) => s.classList.remove("active"));
            document.querySelectorAll(".catalog-panel").forEach((p) => p.classList.add("hidden"));
            sub.classList.add("active");
            $(`cat-${sub.dataset.catalog}`).classList.remove("hidden");
        });
    });

    $("avail-form").addEventListener("submit", searchAvailability);
    $("add-booking-svc-row").addEventListener("click", addBookingServiceRow);
    $("close-booking-detail").addEventListener("click", () => $("booking-detail-card").classList.add("hidden"));
    $("refresh-bookings-btn").addEventListener("click", () => loadReservas().catch((e) => showToast(e.message, "error")));
    $("booking-filter-form").addEventListener("submit", (e) => {
        e.preventDefault();
        loadReservas().catch((err) => showToast(err.message, "error"));
    });

    $("booking-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const date = $("booking-date").value;
            const start = `${date}T${$("booking-start").value}:00`;
            const end = `${date}T${$("booking-end").value}:00`;
            const servicios = [];
            document.querySelectorAll(".booking-svc-row").forEach((row) => {
                servicios.push({
                    servicioId: Number(row.querySelector(".svc-select").value),
                    cantidad: Number(row.querySelector(".svc-qty").value)
                });
            });
            const payload = {
                miembroId: isStaff() ? Number($("booking-member").value) : null,
                salaId: Number($("booking-room").value),
                inicio: start,
                fin: end,
                asistentes: Number($("booking-attendees").value),
                servicios
            };
            const created = await api("/api/reservas", { method: "POST", body: JSON.stringify(payload) });
            showToast(`Reserva #${created.id} creada (Total: $${Number(created.costoTotal).toFixed(2)})`);
            $("booking-services-rows").innerHTML = "";
            await loadReservas();
            if (state.user?.miembroId) await loadMyUsage();
        } catch (err) {
            showToast(err.message, "error");
        }
    });

    $("load-my-usage-btn").addEventListener("click", () => loadMyUsage().catch((e) => showToast(e.message, "error")));
    $("member-filter-form").addEventListener("submit", (e) => {
        e.preventDefault();
        loadMiembros().catch((err) => showToast(err.message, "error"));
    });

    $("member-cancel-edit").addEventListener("click", resetMemberForm);
    $("member-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const editId = $("member-edit-id").value;
            if (editId) {
                await api(`/api/miembros/${editId}`, {
                    method: "PUT",
                    body: JSON.stringify({
                        documento: $("member-doc").value.trim(),
                        nombre: $("member-name").value.trim(),
                        email: $("member-email").value.trim(),
                        planId: Number($("member-plan").value)
                    })
                });
                showToast(`Miembro #${editId} actualizado`);
            } else {
                await api("/api/miembros", {
                    method: "POST",
                    body: JSON.stringify({
                        documento: $("member-doc").value.trim(),
                        nombre: $("member-name").value.trim(),
                        email: $("member-email").value.trim(),
                        planId: Number($("member-plan").value),
                        usuario: $("member-username").value.trim(),
                        contrasena: $("member-password").value
                    })
                });
                showToast("Miembro y cuenta creados");
            }
            resetMemberForm();
            await loadMiembros();
        } catch (err) {
            showToast(err.message, "error");
        }
    });

    // Catalog forms
    $("sede-cancel-edit").addEventListener("click", () => {
        $("sede-form").reset();
        $("sede-edit-id").value = "";
        $("sede-form-title").textContent = "Nueva sede";
        $("sede-cancel-edit").classList.add("hidden");
    });
    $("sede-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const id = $("sede-edit-id").value;
            const body = JSON.stringify({
                nombre: $("sede-nombre").value.trim(),
                ciudad: $("sede-ciudad").value.trim(),
                direccion: $("sede-direccion").value.trim(),
                horaApertura: $("sede-apertura").value,
                horaCierre: $("sede-cierre").value
            });
            await api(id ? `/api/sedes/${id}` : "/api/sedes", { method: id ? "PUT" : "POST", body });
            showToast(id ? "Sede actualizada" : "Sede creada");
            $("sede-cancel-edit").click();
            await loadSedes();
        } catch (err) { showToast(err.message, "error"); }
    });

    $("sala-cancel-edit").addEventListener("click", () => {
        $("sala-form").reset();
        $("sala-edit-id").value = "";
        $("sala-form-title").textContent = "Nueva sala";
        $("sala-activa").checked = true;
        document.querySelectorAll('input[name="sala-equip"]').forEach((cb) => { cb.checked = false; });
        $("sala-cancel-edit").classList.add("hidden");
    });
    $("sala-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const id = $("sala-edit-id").value;
            const equipamientoIds = Array.from(document.querySelectorAll('input[name="sala-equip"]:checked')).map((cb) => Number(cb.value));
            const body = JSON.stringify({
                nombre: $("sala-nombre").value.trim(),
                tipo: $("sala-tipo").value,
                capacidad: Number($("sala-capacidad").value),
                tarifaHora: Number($("sala-tarifa").value),
                activa: $("sala-activa").checked,
                sedeId: Number($("sala-sede").value),
                equipamientoIds
            });
            await api(id ? `/api/salas/${id}` : "/api/salas", { method: id ? "PUT" : "POST", body });
            showToast(id ? "Sala actualizada" : "Sala creada");
            $("sala-cancel-edit").click();
            await loadSalas();
        } catch (err) { showToast(err.message, "error"); }
    });

    $("equip-cancel-edit").addEventListener("click", () => {
        $("equip-form").reset();
        $("equip-edit-id").value = "";
        $("equip-form-title").textContent = "Nuevo equipamiento";
        $("equip-cancel-edit").classList.add("hidden");
    });
    $("equip-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const id = $("equip-edit-id").value;
            const body = JSON.stringify({ nombre: $("equip-nombre").value.trim() });
            await api(id ? `/api/equipamientos/${id}` : "/api/equipamientos", { method: id ? "PUT" : "POST", body });
            showToast(id ? "Equipamiento actualizado" : "Equipamiento creado");
            $("equip-cancel-edit").click();
            await loadEquipamientos();
        } catch (err) { showToast(err.message, "error"); }
    });

    $("svc-cancel-edit").addEventListener("click", () => {
        $("svc-form").reset();
        $("svc-edit-id").value = "";
        $("svc-form-title").textContent = "Nuevo servicio adicional";
        $("svc-cancel-edit").classList.add("hidden");
    });
    $("svc-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const id = $("svc-edit-id").value;
            const body = JSON.stringify({
                nombre: $("svc-nombre").value.trim(),
                precioUnitario: Number($("svc-precio").value)
            });
            await api(id ? `/api/servicios-adicionales/${id}` : "/api/servicios-adicionales", { method: id ? "PUT" : "POST", body });
            showToast(id ? "Servicio actualizado" : "Servicio creado");
            $("svc-cancel-edit").click();
            await loadServicios();
        } catch (err) { showToast(err.message, "error"); }
    });

    $("plan-cancel-edit").addEventListener("click", () => {
        $("plan-form").reset();
        $("plan-edit-id").value = "";
        $("plan-form-title").textContent = "Nuevo plan";
        $("plan-cancel-edit").classList.add("hidden");
    });
    $("plan-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
            const id = $("plan-edit-id").value;
            const body = JSON.stringify({
                nombre: $("plan-nombre").value.trim(),
                horasIncluidas: Number($("plan-horas").value),
                descuentoExcedente: Number($("plan-descuento").value),
                maxReservasActivas: Number($("plan-max").value)
            });
            await api(id ? `/api/planes/${id}` : "/api/planes", { method: id ? "PUT" : "POST", body });
            showToast(id ? "Plan actualizado" : "Plan creado");
            $("plan-cancel-edit").click();
            await loadPlanes();
        } catch (err) { showToast(err.message, "error"); }
    });

    resetMemberForm();

    if (state.token) {
        try {
            state.user = await api("/auth/perfil");
            await enterApp();
        } catch {
            logout();
        }
    }
});
