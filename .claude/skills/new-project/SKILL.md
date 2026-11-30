---
name: new-project
description: Create a new project folder from the templates (project.yml with input paths and standards, STATUS.md, decisions, questions, brief, work-orders). Use when the user starts migrating or building a new application.
argument-hint: "<project-name>"
---

# New project

Argument: `$ARGUMENTS` is the project name, in kebab-case. Convert it if needed.

1. **Check where you are.**
   - If the workspace root has its own `project.yml`, this is a single-project workspace. Say so, suggest creating the project in the shared migration workspace instead, and stop.
   - If `projects/<name>/` already exists, say so and stop.
2. **Ask the user**, in one AskUserQuestion call, only for what you cannot find yourself:
   - the legacy code base path (check that it exists), or "none" for a new build;
   - the legacy database type and where the schema/DDL is (or "unknown");
   - whether the default stack in `templates/project.yml` fits, or what to change;
   - whether to write unit or integration tests.
3. **Create the project folder:**
   ```
   projects/<name>/
     project.yml        from templates/project.yml, filled in (paths, stack, standards)
     STATUS.md          from the template; name filled in; a log line with today's date
     decisions.md       from the template
     questions.md       from the template
     input/brief.md     from templates/brief.md
     input/reference/   SME material (Word, PDF, notes)
     work-orders/       work orders for the agents
     docs/api/  db/  apps/  verification/
   ```
   If the SME's documents are Word files, put them in `docs/source/` and generate readable Markdown with `python -I tools/docx_to_md.py docs/source docs/text`.
4. **Fill in the brief.** If the user already gave the brief in the conversation, write it into `input/brief.md` under the matching headings.
5. **Take a quick look at the legacy code:** top-level folders, build files, languages and rough size. Add what you find to the `STATUS.md` log.
6. **Tell the user:**
   - the folder path;
   - to fill in `input/brief.md`, or paste the brief;
   - then to run `/migrate <name>`, or to give any agent a task directly (`@agent-<name> ...`).
