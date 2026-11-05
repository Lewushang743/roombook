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
            div.onclick = () => bookSeat(s.seatId);
        }
        box.appendChild(div);
    });
}

async function loadMyReservations() {
    const res = await fetch('/api/reservations/my?userId=' + USER_ID);
    const body = await res.json();
    if (body.code !== 0) {
        showMsg(body.msg, true);
        return;
    }
    renderMyReservations(body.data);
}

function renderMyReservations(list) {
    const box = byId('myList');
    box.innerHTML = '';

    if (list.length === 0) {
        const div = document.createElement('div');
        div.className = 'empty';
        div.textContent = '暂无预约';
        box.appendChild(div);
        return;
    }

    list.forEach(item => {
        const row = document.createElement('div');
        row.className = 'my-item';

        const info = document.createElement('span');
        info.textContent = item.roomName + ' · ' + item.seatNo + ' 号 · '
            + item.bookDate + ' · ' + item.startSlot + ':00 - ' + item.endSlot + ':00';

        const btn = document.createElement('button');
        btn.className = 'cancel';
        btn.textContent = '取消';
        btn.onclick = () => cancelReservation(item.id);

        row.appendChild(info);
        row.appendChild(btn);
        box.appendChild(row);
    });
}

async function refreshAll() {
    await loadSeats();
    await loadMyReservations();
}

async function bookSeat(seatId) {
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
        showMsg('已预约：' + body.data.roomName + ' ' + body.data.seatNo + ' 号，'
            + body.data.bookDate + ' ' + body.data.startSlot + ':00 - ' + body.data.endSlot + ':00', false);
    } else {
        showMsg(body.msg, true);
    }
    await refreshAll();
}

async function cancelReservation(id) {
    const res = await fetch('/api/reservations/' + id, { method: 'DELETE' });
    const body = await res.json();
    if (body.code === 0) {
        showMsg('已取消预约', false);
    } else {
        showMsg(body.msg, true);
    }
    await refreshAll();
}

byId('refresh').onclick = refreshAll;
byId('roomId').onchange = refreshAll;
byId('bookDate').onchange = refreshAll;
byId('startSlot').onchange = refreshAll;
byId('endSlot').onchange = refreshAll;
byId('bookDate').value = todayISO();
fillSlots();

(async () => {
    await loadRooms();
    await refreshAll();
})();
