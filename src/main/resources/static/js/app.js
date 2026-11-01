const USER_ID = 1;

const byId = id => document.getElementById(id);

function todayISO() {
    const d = new Date();
    return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

function fillSlots() {
    for (let i = 8; i <= 21; i++) {
        byId('startSlot').add(new Option(i + ':00', String(i)));
    }
    for (let i = 9; i <= 22; i++) {
        byId('endSlot').add(new Option(i + ':00', String(i)));
    }
    byId('startSlot').value = '8';
    byId('endSlot').value = '10';
}

function showMsg(text, isErr) {
    const el = byId('msg');
    el.textContent = text;
    el.className = 'msg ' + (isErr ? 'err' : 'ok');
}

async function loadRooms() {
    const res = await fetch('/api/rooms');
    const body = await res.json();
    const sel = byId('roomId');
    sel.innerHTML = '';
    body.data.forEach(r => sel.add(new Option(r.name, String(r.id))));
}

async function loadSeats() {
    const params = new URLSearchParams({
        roomId: byId('roomId').value,
        bookDate: byId('bookDate').value,
        startSlot: byId('startSlot').value,
        endSlot: byId('endSlot').value
    });
    const res = await fetch('/api/seats/available?' + params);
    const body = await res.json();
    if (body.code !== 0) {
        showMsg(body.msg, true);
        return;
    }
    renderSeats(body.data);
}

function renderSeats(seats) {
    const box = byId('seats');
    box.innerHTML = '';
    seats.forEach(s => {
        const div = document.createElement('div');
        div.className = 'seat' + (s.available ? '' : ' taken');
        div.textContent = s.seatNo + ' 号';
        if (s.available) {
            div.onclick = () => bookSeat(s.seatId, s.seatNo);
        }
        box.appendChild(div);
    });
}

async function bookSeat(seatId, seatNo) {
    const payload = {
        userId: USER_ID,
        seatId: seatId,
        bookDate: byId('bookDate').value,
        startSlot: Number(byId('startSlot').value),
        endSlot: Number(byId('endSlot').value)
    };
    const res = await fetch('/api/reservations', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    const body = await res.json();
    if (body.code === 0) {
        showMsg('已预约 ' + seatNo + ' 号，预约 id ' + body.data.id, false);
    } else {
        showMsg(body.msg, true);
    }
    await loadSeats();
}

byId('refresh').onclick = loadSeats;
byId('roomId').onchange = loadSeats;
byId('bookDate').onchange = loadSeats;
byId('startSlot').onchange = loadSeats;
byId('endSlot').onchange = loadSeats;
 byId('bookDate').value = todayISO();
fillSlots();

(async () => {
    await loadRooms();
    await loadSeats();
})();
