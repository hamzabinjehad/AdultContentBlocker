# Discord changelog

Short build notes for testers go to the public Discord channel `#changelog`.
GitHub release notes stay in GitHub. They often include signing details and
other internal text, and this workflow never sends them.

Android first, more platforms soon.

The message is an embed titled `📦 Unlure` plus the version, with **What's new**
and **What to test** when those words are present. The footer is always
`Found a bug? Tell us in 🐞│bug-reports.` Nothing in the post links back to
this repository, a release asset, a hash, or a commit.

## Set the secret

The workflow reads the webhook from the repository secret
`DISCORD_CHANGELOG_WEBHOOK`.

1. In Discord, open `#changelog` → Edit Channel → Integrations → Webhooks → New Webhook, and copy the webhook URL.
2. In GitHub, open Settings → Secrets and variables → Actions → New repository secret.
3. Name the secret `DISCORD_CHANGELOG_WEBHOOK`.
4. Paste the webhook URL as the value.

Use a repository secret. This workflow does not select a GitHub environment,
so a secret stored only on an environment is invisible. When the secret is
missing, the run does not post and still finishes successfully. The job
summary says the secret is not set. A value that is not a Discord webhook
URL (`https://discord.com/api/webhooks/...`) fails the run, so a wrong secret
is not mistaken for a successful post.

## Post an update by hand

Open Actions → Discord changelog → Run workflow.

| Input | Required | What to type |
|---|---|---|
| `version` | yes | The version testers should see, such as `1.6.0` |
| `whats_new` | yes | What changed |
| `what_to_test` | no | What a tester should try |
| `download_note` | no | Where the build is, in your own words |

In the web form, type `\n` where you want a line break. From a terminal, real
newlines are kept:

```bash
gh workflow run discord-changelog.yml \
  -f version=1.6.0 \
  -f whats_new="$(cat <<'EOF'
- The home screen opens faster
- The block list updates on its own
EOF
)" \
  -f what_to_test="Install over your current build and open the home screen." \
  -f download_note="The build is in the tester thread."
```

Do not paste a link to this repository, a release file, a hash, or a commit.
Those are removed before the post, and a note that is only those things is
not sent.

## The `## For testers` release section

Publishing a release runs the same post. Saving a draft does not. The tag is
the version testers see, with one leading `v` removed, so tag `v1.6.0` is
shown as `1.6.0`.

The release is posted only when its body has a heading line that is exactly
`## For testers`. Capitalization does not matter, and a trailing colon is
fine. The post is the text under that heading, and it stops at the next `## `
heading. Extra words on the heading line (`## For testers please read`) do
not match, and nothing is posted. A release with no such section finishes
successfully and writes that to the job summary.

Write the section for a tester. Leave signing notes, keystore paths,
verification hashes, commit ids, the Hisn name, and links to this repository
in the other sections. A line inside the tester section is still dropped if
it contains those, and a GitHub link or a long hash on a line is removed.
Do not rely on that filter.

```markdown
## Internal

Signing notes, keystore paths, verification hashes, and commit ids stay here.
They are not posted.

## For testers

### What's new
- The home screen opens faster.

### What to test
- Install over your current build and open the home screen.

The build is in the tester thread.

## Also internal

Anything from this heading on stays in GitHub too.
```

`### What's new` and `### What to test` (or the same words in bold, or on a
line by themselves) become the two sections of the Discord note. Any other
words in the tester section are included. `###` headings are shown in bold
because Discord does not render them.

## Tests

Pull requests that touch this workflow run the extractor tests and do not
post. Locally:

```bash
python3 -m unittest discover -s script -p 'test_discord_changelog.py' -v
```
