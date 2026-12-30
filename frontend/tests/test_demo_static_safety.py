import json
import unittest
from html.parser import HTMLParser
from pathlib import Path


FRONTEND = Path(__file__).resolve().parents[1]


class FormInspector(HTMLParser):
    def __init__(self):
        super().__init__()
        self.forms = []
        self.file_inputs = 0
        self.hidden_form_active = False

    def handle_starttag(self, tag, attrs):
        attributes = dict(attrs)
        if tag == "form":
            self.hidden_form_active = "hidden" in attributes
            self.forms.append(self.hidden_form_active)
        elif tag == "input" and attributes.get("type") == "file" and not self.hidden_form_active:
            self.file_inputs += 1

    def handle_endtag(self, tag):
        if tag == "form":
            self.hidden_form_active = False


class DemoStaticSafetyTests(unittest.TestCase):
    def inspect_page(self, filename):
        parser = FormInspector()
        parser.feed((FRONTEND / filename).read_text(encoding="utf-8"))
        return parser

    def test_demo_account_forms_use_only_synthetic_profile_data(self):
        for page, role in (
            ("worker-register.html", "worker"),
            ("employer-register.html", "employer"),
        ):
            with self.subTest(page=page):
                parser = self.inspect_page(page)
                content = (FRONTEND / page).read_text(encoding="utf-8")
                self.assertEqual(parser.forms, [False])
                self.assertIn('data-form="demo-account"', content)
                self.assertIn(f'data-role="{role}"', content)
                self.assertIn("data-demo-account-login-id", content)
                self.assertNotIn('name="phone"', content)
                self.assertNotIn('name="fullName"', content)
                self.assertNotIn('name="dateOfBirth"', content)
                self.assertNotIn('type="file"', content)

    def test_recovery_and_employer_verification_forms_remain_disabled(self):
        for page in ("password-recovery.html", "employer-verification.html"):
            with self.subTest(page=page):
                parser = self.inspect_page(page)
                self.assertTrue(parser.forms)
                self.assertTrue(all(parser.forms))

    def test_demo_verification_pages_render_no_file_upload_controls(self):
        for page in ("worker-verification.html", "employer-verification.html"):
            with self.subTest(page=page):
                self.assertEqual(self.inspect_page(page).file_inputs, 0)

    def test_vercel_api_proxy_rewrites_to_the_demo_backend(self):
        config = json.loads((FRONTEND / "vercel.json").read_text(encoding="utf-8"))
        api_rewrite = next(rewrite for rewrite in config["rewrites"] if rewrite["source"] == "/api/:path*")
        self.assertEqual(
            api_rewrite["destination"],
            "https://maid-job-portal-api.onrender.com/api/:path*",
        )


if __name__ == "__main__":
    unittest.main()
