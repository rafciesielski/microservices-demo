# Project Warsaw — Workstation bootstrap

Target: a fresh Ubuntu 26.04 LTS (Resolute Raccoon) installation, either native Linux or WSL2. Use a separate WSL distribution or a new machine if you want to preserve your existing environment.

## 1. Update Ubuntu and install prerequisites

```bash
sudo apt update
sudo apt upgrade -y
sudo apt install -y git curl ca-certificates unzip tar coreutils
```

Check that systemd is running:

```bash
ps -p 1 -o comm=
```

Expected output: `systemd`. On WSL2, follow the [Microsoft systemd guide](https://learn.microsoft.com/windows/wsl/systemd) if necessary.

## 2. Install Docker Engine

Install native Docker Engine from the official Ubuntu package repository. Do not combine this setup with Docker Desktop integration in the same WSL distribution.

```bash
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc

sudo tee /etc/apt/sources.list.d/docker.sources > /dev/null <<EOF_DOCKER
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: $(. /etc/os-release && echo "$VERSION_CODENAME")
Components: stable
Architectures: $(dpkg --print-architecture)
Signed-By: /etc/apt/keyrings/docker.asc
EOF_DOCKER

sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker
```

To use Docker and k3d without sudo on this personal development machine, add your account to the docker group. This group grants root-equivalent access.

```bash
sudo usermod -aG docker "$USER"
newgrp docker
docker run --rm hello-world
docker compose version
```

Reference: [Docker Engine installation](https://docs.docker.com/engine/install/ubuntu/).

## 3. Install mise

Download the official installer, inspect it if desired, then run it as your user.

```bash
curl -fsSL https://mise.run -o /tmp/mise-install.sh
sh /tmp/mise-install.sh
rm /tmp/mise-install.sh
```

Enable mise in Bash:

```bash
activation='eval "$(~/.local/bin/mise activate bash)"'
grep -qxF "$activation" ~/.bashrc || printf '%s\n' "$activation" >> ~/.bashrc
source ~/.bashrc
mise --version
```

Reference: [mise installation](https://mise.jdx.dev/installing-mise.html).

## 4. Clone Project Warsaw

Clone the existing fork and the active Warsaw branch:

```bash
mkdir -p ~/projects
cd ~/projects
git clone --branch warsaw-v2 https://github.com/rafciesielski/microservices-demo.git warsaw
cd warsaw
git remote add upstream https://github.com/GoogleCloudPlatform/microservices-demo.git
git remote -v
```

For WSL2, keep the repository in the Linux filesystem rather than under /mnt/c. The upstream remote is only required once per clone. The original source is [Google Online Boutique](https://github.com/GoogleCloudPlatform/microservices-demo).

## 5. Install project tools

The repository already contains `mise.toml`, task definitions under `.mise/`, and the Zellij layout under `.zellij/`. Review the configuration before trusting it.

```bash
mise trust
mise install
mise ls
mise tasks
```

The manifest manages tool versions, including Kubernetes clients, terminal tools, Node.js, Backlog.md and AI tooling. Do not reinstall these tools manually. Docker Engine and mise itself are host prerequisites.

## 6. Start the local cluster

Create the cluster on a fresh machine:

```bash
mise run k8s:create
mise run k8s:status
```

For an existing, stopped cluster, use `mise run k8s:start` instead. Use `mise run k8s:stop` to stop it without deleting it.

## 7. Explore the terminal tools

| Command | Purpose |
| --- | --- |
| `mise run k8s:k9s` | Browse Kubernetes pods, deployments, services and logs. |
| `lazydocker` | Browse Docker containers, images, volumes and logs. |
| `lazygit` | Browse Git changes, commits and branches. |
| `btop` | Monitor CPU, memory, disks and network transfer. |
| `stern --context k3d-warsaw -n default .` | Follow logs from multiple application pods. |
| `kubectl --context k3d-warsaw top pods -A` | Inspect Kubernetes pod resource usage. |
| `tokscale` | Inspect local coding-agent token usage. |

Start with read-only exploration. Review actions that modify resources before confirming.

- [K9s](https://terminaltrove.com/k9s/)
- [Lazydocker](https://terminaltrove.com/lazydocker/)
- [Lazygit](https://terminaltrove.com/lazygit/)
- [btop](https://terminaltrove.com/btop/)
- [Stern](https://github.com/stern/stern)
- [Tokscale](https://terminaltrove.com/tokscale/)

The manifest pins tool versions. Add other tools and language runtimes only when needed.

## 8. Use Backlog.md

Backlog.md is already initialized in the repository. Do not run `backlog init` on a normal checkout.

The initial configuration is:

| Setting | Value |
| --- | --- |
| Project name | Project Warsaw |
| Project files | `backlog/` |
| Configuration | `backlog.config.yml` in the project root |
| Task prefix | `task` |
| Advanced settings | No |
| Install instructions in AGENTS.md | No |
| Git integration | Enabled |

Use the native CLI for daily work:

```bash
backlog task list
backlog board
backlog browser --port 8090
```

Task titles follow the `[Component] Action` convention. For example, `[Cart] Evaluate Redis alternatives`. Add a description, labels, acceptance criteria and Definition of Done when useful. Only create tasks that are not already in the backlog.

Reference: [Backlog.md](https://github.com/MrLesk/Backlog.md).

## 9. Authenticate with GitHub

GitHub CLI is installed through mise. Authenticate on each new machine:

```bash
gh auth login
gh auth setup-git
gh auth status
```

Choose GitHub.com and HTTPS when prompted. Set your Git commit name and email if they are not configured already.

On a minimal WSL installation, GitHub CLI may store credentials in a local plaintext file rather than a system keyring. Prefer a system credential store when available. Never copy credentials into the repository or commit tokens, API keys or personal authentication files.

## 10. Authenticate with Codex

Codex CLI is installed through mise.

```bash
codex --version
codex login
```

Use your ChatGPT account. Run `codex` from the repository root when needed. Tokscale can read local session records; no Tokscale account or API key is required for basic token statistics.

```bash
tokscale
tokscale codex status
```

## 11. Deploy the application

With the cluster running:

```bash
mise run app:deploy
mise run app:status
mise run app:forward
```

Wait for the application pods to be ready before port-forwarding. Open [http://localhost:8080](http://localhost:8080) in your browser. The port-forward task must remain running while you use the application.

## 12. Start the terminal workspaces

### Development workspace

```bash
mise run workspace:dev
```

The workspace contains:

1. backlog
2. codex
3. tokscale
4. lazygit
5. cmd

### Runtime workspace

Start the local Kubernetes cluster first.

```bash
mise run workspace:runtime
```

The workspace contains:

1. btop
2. lazydocker
3. k9s
4. stern
5. cmd

### Session management

List existing Zellij sessions:

```bash
zellij list-sessions
```

Reconnect to an existing session:

```bash
zellij attach warsaw-dev
zellij attach warsaw-runtime
```

To recreate a workspace layout, exit the corresponding session and delete its saved state:

```bash
zellij delete-session warsaw-dev
mise run workspace:dev
```

Or:

```bash
zellij delete-session warsaw-runtime
mise run workspace:runtime
```

Only delete sessions that have exited and contain no work you need to restore.

Reference: [Zellij documentation](https://zellij.dev/documentation/).
