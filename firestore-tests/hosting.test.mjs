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

  for (const path of Object.keys(PAGES)) {
    test(`${path} shows the contact address as text and loads nothing from elsewhere`, () => {
      const html = read(path);
      assert.ok(html.includes(`>${CONTACT}</a>`), 'the visible address is the contact address');
      assert.doesNotMatch(html, /\ssrc=|url\(|@import/);
    });
  }

  // Each hosted page is generated from its markdown source: the sentences Google Play
  // reviewers check must say the same in both.
  const SOURCES = {
    'hosting/public/delete-account.html': 'docs/playstore/Account_Deletion.md',
    'hosting/public/privacy.html': 'docs/playstore/Privacy_Policy.md',
  };
  const both = (path, phrase) => {
    assert.ok(read(path).includes(phrase), `${path} says "${phrase}"`);
    assert.ok(read(SOURCES[path]).includes(phrase), `${SOURCES[path]} says "${phrase}"`);
  };

  for (const path of Object.keys(PAGES)) {
    test(`${path} says exactly what stays and for how long`, () => {
      both(path, '30 days');
      both(path, 'account ID, join date and contribution totals');
      both(path, 'who recorded or reversed them');
      both(path, 'for as long as the circle exists');
      both(path, 'up to 90 days');
      both(path, 'within 14 days');
      both(path, 'when you delete in the app');
    });
  }

  test('the privacy policy describes crash reports and security truthfully', () => {
    for (const path of ['hosting/public/privacy.html', 'docs/playstore/Privacy_Policy.md']) {
      const text = read(path);
      assert.doesNotMatch(text, /TLS 1\.3|[Aa]nonymous|anonymized|performance metrics/);
      assert.ok(text.includes('installation ID'), `${path} names the Crashlytics installation ID`);
      assert.ok(text.includes('profile photo'), `${path} names the Google profile photo link`);
    }
  });

  test('the privacy policy says signing out removes the offline copy (ADR 0010)', () => {
    both('hosting/public/privacy.html', 'Signing out or deleting your account removes it');
  });

  // The app's own words (redesign spec 7): circles, entries and members, not ledgers,
  // transactions or stakeholders. Members are added by their Gmail address, not invited.
  const OLD_WORDS = /\b(stakeholders?|kyc|ledgers?|transactions?|invited|invitations?|workspaces?|audit trail)\b/i;

  test('the privacy policy uses the app\'s own words', () => {
    for (const path of ['hosting/public/privacy.html', 'docs/playstore/Privacy_Policy.md']) {
      const lines = read(path).split('\n').filter((line) => OLD_WORDS.test(line));
      assert.deepEqual(lines, [], `${path} has old wording`);
    }
  });

  test('the Play listing fits its limits and says only what the app does', () => {
    const guide = read('docs/playstore/Play_Store_Listing_and_Policy_Guide.md');
    const listing = guide.slice(0, guide.indexOf('## 2.'));
    const blocks = [...listing.matchAll(/```text\n([\s\S]*?)\n```/g)].map((m) => m[1]);
    assert.equal(blocks.length, 3, 'title, short description and full description');
    const [title, short, full] = blocks;
    assert.ok(title.length <= 30, `title is ${title.length} characters`);
    assert.ok(short.length <= 80, `short description is ${short.length} characters`);
    assert.ok(full.length <= 4000, `full description is ${full.length} characters`);
    for (const text of blocks) {
      assert.doesNotMatch(text, OLD_WORDS);
      // A record-keeping app: no investment wording that reads as a financial service.
      assert.doesNotMatch(text, /invest|syndicate|capital|partnership|5-field|tamper|\b[A-Z]{4,}\b/);
    }
    assert.doesNotMatch(guide, /TLS 1\.3/);
  });

  test('the owner runbook finds every record and blocks the account first', () => {
    const text = read('docs/playstore/Account_Deletion_Runbook.md');
    assert.ok(text.includes('lower-cased'), 'queries use the lower-cased email');
    assert.ok(text.includes('adminId'), 'the admin is found by adminId as well as adminEmail');
    assert.ok(text.includes('Disable account'), 'the sign-in is disabled before anything else');
  });
});
