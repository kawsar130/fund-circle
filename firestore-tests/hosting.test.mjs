// The privacy policy and account deletion pages that Google Play links to, served by Firebase Hosting.
import { readFileSync, existsSync } from 'node:fs';
import { describe, test } from 'node:test';
import assert from 'node:assert/strict';

const root = new URL('../', import.meta.url);
const read = (path) => readFileSync(new URL(path, root), 'utf8');
const CONTACT = 'kawsarahmed130m+fundcircle@gmail.com';
const PAGES = {
  'hosting/public/privacy.html': 'Fund Circle Privacy Policy',
  'hosting/public/delete-account.html': 'Delete your Fund Circle account',
};

describe('hosted policy pages', () => {
  test('firebase.json serves hosting/public with clean URLs', () => {
    const hosting = JSON.parse(read('firebase.json')).hosting;
    assert.ok(hosting, 'firebase.json has a hosting section');
    assert.equal(hosting.public, 'hosting/public');
    assert.equal(hosting.cleanUrls, true);
  });

  for (const [path, title] of Object.entries(PAGES)) {
    test(`${path} exists with its title, a viewport and the contact address`, () => {
      assert.ok(existsSync(new URL(path, root)), `${path} exists`);
      const html = read(path);
      assert.match(html, new RegExp(`<title>${title}</title>`));
      assert.match(html, /<meta name="viewport"/);
      assert.ok(html.includes(`mailto:${CONTACT}`), 'links the contact address');
    });

    test(`${path} links only to the agreed pages and the contact address`, () => {
      const links = [...read(path).matchAll(/href="([^"]+)"/g)].map((m) => m[1]);
      const allowed = (href) =>
        href.startsWith(`mailto:${CONTACT}`) || ['/privacy', '/delete-account', 'https://policies.google.com/privacy'].includes(href);
      assert.deepEqual(links.filter((href) => !allowed(href)), []);
    });
  }

  test('the deletion page says what is kept and the 30-day promise', () => {
    const html = read('hosting/public/delete-account.html');
    assert.match(html, /30 days/);
    assert.match(html, /stay/);
  });
});
