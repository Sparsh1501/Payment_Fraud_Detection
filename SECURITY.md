# Security Policy

## Supported versions

This project follows the latest released minor version on `main`. Security
fixes are applied to that line.

| Version | Supported |
| --- | --- |
| latest `main` / `1.x` | Yes |
| older versions | No |

## Reporting a vulnerability

**Please do not open public GitHub issues for security vulnerabilities.**

If you believe you have found a security issue in the Java orchestrator,
the Python ML service, the Docker setup, or any related infrastructure,
please report it privately:

1. Use GitHub's [private vulnerability reporting](https://docs.github.com/en/code-security/security-advisories/guidance-on-reporting-and-writing-information-about-vulnerabilities/privately-reporting-a-security-vulnerability)
   feature on this repository ("Security" tab → "Report a vulnerability"),
   **or**
2. Email the maintainers directly (see the repository owner's GitHub profile).

Please include:

- A description of the issue.
- Steps to reproduce, or a proof of concept.
- The impact you believe it has.
- Any suggested mitigation.

We will acknowledge your report within **5 business days** and aim to provide
a remediation plan within **30 days** for confirmed vulnerabilities.

## Scope

In scope:

- Authentication / authorisation flaws in the dashboard REST API.
- Injection or deserialisation issues in Kafka payload handling.
- Vulnerabilities in the ML scoring service that could lead to RCE, DoS, or
  data exfiltration.
- Insecure defaults in the Docker / Compose setup.
- Dependency vulnerabilities with a confirmed exploit path in this project.

Out of scope:

- Findings from automated scanners without a verified exploit path.
- Theoretical issues without a clear attack scenario.
- Self-inflicted misconfiguration (e.g. running with the example `.env`
  credentials in production).

## Disclosure

We follow coordinated disclosure. Once a fix is released, we will publish a
GitHub Security Advisory crediting the reporter (unless they request to remain
anonymous).
