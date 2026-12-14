import plistlib
import unittest
from pathlib import Path

PUBLIC = Path(__file__).resolve().parents[1] / 'public'

class AppleSetup(unittest.TestCase):
    def test_removable_dns_only(self):
        profile = plistlib.loads((PUBLIC / 'unlure-dns.mobileconfig').read_bytes())
        self.assertEqual(profile['PayloadType'], 'Configuration')
        self.assertIs(profile['PayloadRemovalDisallowed'], False)
        dns, = profile['PayloadContent']
        self.assertEqual(dns['PayloadType'], 'com.apple.dnsSettings.managed')
        self.assertFalse(dns.get('ProhibitDisablement'))
        self.assertEqual(dns['DNSSettings']['DNSProtocol'], 'HTTPS')
        self.assertEqual(dns['DNSSettings']['ServerURL'], 'https://family.cloudflare-dns.com/dns-query')
        self.assertNotEqual(dns['PayloadUUID'], profile['PayloadUUID'])

    def test_disclosure_and_recovery(self):
        page = (PUBLIC / 'apple.html').read_text()
        self.assertIn('href="/apple"', (PUBLIC / 'connect.html').read_text())
        self.assertIn('application/x-apple-aspen-config', (PUBLIC / '_headers').read_text())
        self.assertLess(page.index('unsigned, removable'), page.index('href="/unlure-dns.mobileconfig"'))
        for term in ('all apps', 'Remove Profile', 'Limit Adult Websites', 'Allow deletion again'):
            self.assertIn(term, page)
        self.assertNotIn('<script', page)
        self.assertNotIn('<form', page)
