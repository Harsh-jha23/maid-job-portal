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

    def test_registration_recovery_and_employer_verification_forms_are_hidden(self):
        for page in (
            "worker-register.html",
            "employer-register.html",
            "password-recovery.html",
            "employer-verification.html",
        ):
            with self.subTest(page=page):
                parser = self.inspect_page(page)
                self.assertTrue(parser.forms)
                self.assertTrue(all(parser.forms))

    def test_demo_verification_pages_render_no_file_upload_controls(self):
        for page in ("worker-verification.html", "employer-verification.html"):
            with self.subTest(page=page):
                self.assertEqual(self.inspect_page(page).file_inputs, 0)

    def test_vercel_api_proxy_uses_backend_environment_variable(self):
        config = json.loads((FRONTEND / "vercel.json").read_text(encoding="utf-8"))
        api_route = next(route for route in config["routes"] if route["src"] == "/api/(.*)")
        self.assertEqual(api_route["dest"], "${BACKEND_URL}/api/$1")
        self.assertIn("BACKEND_URL", api_route["env"])


if __name__ == "__main__":
    unittest.main()
