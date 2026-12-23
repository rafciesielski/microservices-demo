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

## 4. Clone the project

Create a fork on GitHub if you want to push your changes there. Clone your fork, or use the upstream repository for a local experiment. Use a new directory.

```bash
mkdir -p ~/projects
cd ~/projects
git clone https://github.com/GoogleCloudPlatform/microservices-demo.git warsaw
cd warsaw
```

For WSL2, keep the repository in the Linux filesystem rather than under /mnt/c.

## 5. Install project tools

Place the supplied `mise.toml` in the repository root. Read it before trusting it.

```bash
mise trust
mise install
mise ls
```

The manifest installs the Kubernetes client, k3d and three terminal interfaces. Docker Engine and mise itself are host prerequisites, not project tools.

## 6. Start the local cluster

```bash
mise run k8s:create
mise run k8s:status
```

The selected kubectl minor version matches the k3s minor version reported by the previous Warsaw k3d installation. Check the actual server version on the new installation.

## 7. Explore the terminal tools

| Command | Purpose |
| --- | --- |
| `k9s --context k3d-warsaw` | Browse pods, deployments, services and logs. |
| `lazydocker` | Browse Docker containers, images, volumes and logs. |
| `lazygit` | Browse Git changes, commits and branches. |

Start with read-only exploration. All three interfaces also provide actions that modify resources; review those actions before confirming.

- [K9s](https://terminaltrove.com/k9s/)
- [Lazydocker](https://terminaltrove.com/lazydocker/)
- [Lazygit](https://terminaltrove.com/lazygit/)

The initial manifest pins selected versions rather than automatically taking the newest releases. Language runtimes, Helm, Skaffold and AI tools can be added later when needed.

## 8. Initialize Backlog.md

Backlog.md and Node.js are installed through mise. Initialize the backlog only if the project does not already contain `backlog.config.yml` and the `backlog/` directory.

```bash
backlog init "Project Warsaw"
```

Select the following options:

| Setting | Value |
| --- | --- |
| Project files | `backlog/` (default) |
| Configuration | `backlog.config.yml` in the project root |
| Task prefix | `task` (default) |
| Advanced settings | No |
| Install instructions in AGENTS.md | No |

Git integration is enabled. Keep the backlog directory and configuration under version control. Existing checkouts do not need to be initialized again.

### Usage

```bash
backlog task list
backlog board
backlog browser --port 8090
```

Create a task when needed, for example:

```bash
backlog task create "Replace Redis with Valkey"
```

Reference: [Backlog.md](https://github.com/MrLesk/Backlog.md).
