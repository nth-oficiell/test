// Owner page: asks /api/labels with the code, decodes the payload with the
// SHA-256 of the code and checks the SHA-256 the Worker pinned. Nothing
// readable ever comes out of the network by itself: a wrong code gets a 401.

const form = document.querySelector('#unlock');
const input = document.querySelector('#code');
const message = document.querySelector('#message');
const result = document.querySelector('#result');
const line = document.querySelector('#line');
const copy = document.querySelector('#copy');

async function sha256Hex(text) {
  const data = new TextEncoder().encode(text);
  const hash = await crypto.subtle.digest('SHA-256', data);
  return [...new Uint8Array(hash)].map((byte) => byte.toString(16).padStart(2, '0')).join('');
}

function say(text, bad) {
  message.textContent = text;
  message.classList.toggle('bad', Boolean(bad));
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  result.hidden = true;
  const code = input.value.trim();
  if (code.length < 16) {
    say('Wrong code.', true);
    return;
  }

  say('Checking…');
  try {
    const response = await fetch('/api/labels', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ code }),
      cache: 'no-store',
    });
    if (!response.ok) {
      say('Wrong code.', true);
      return;
    }

    const body = await response.json();
    const digest = await sha256Hex(code);
    const key = new TextEncoder().encode(digest);
    const payload = Uint8Array.from(atob(body.payload), (character) => character.charCodeAt(0));
    const json = new TextDecoder().decode(payload.map((value, index) => value ^ key[index % key.length]));

    if ((await sha256Hex(json)) !== body.sha256) {
      say('The page answered with altered data.', true);
      return;
    }

    const labels = JSON.parse(json);
    if (typeof labels.line !== 'string' || typeof labels.copy !== 'string') {
      say('The page answered with altered data.', true);
      return;
    }

    line.textContent = `/${labels.line}`;
    copy.textContent = `/${labels.copy}`;
    result.hidden = false;
    say('');
  } catch {
    say('Network error.', true);
  }
});

for (const button of document.querySelectorAll('[data-copy]')) {
  button.addEventListener('click', async () => {
    const target = document.querySelector(`#${button.dataset.copy}`);
    try {
      await navigator.clipboard.writeText(target.textContent);
      button.textContent = 'Copied';
      setTimeout(() => {
        button.textContent = 'Copy';
      }, 1200);
    } catch {
      button.textContent = 'Select it';
    }
  });
}
