# PeerSphere

**PeerSphere** is a microservices-based peer-learning and campus-engagement platform. It brings together student identity and profiles, subject learning, peer discussions, communities, mentorship, volunteering, and contribution points in one system.

This repository contains four domain microservices, an API Gateway, PostgreSQL persistence, and RabbitMQ-based event processing. The services can be run individually for development or deployed together to a local Kubernetes cluster using Minikube.

> **Deployment note:** The Minikube manifests in `k8s/` use locally built Docker images (`imagePullPolicy: Never`). Each developer must build and load the images into their own Minikube cluster and create the required Kubernetes Secrets before deploying the application.

---

## Contents

- [Project overview](#project-overview)
- [Architecture](#architecture)
- [Services and ports](#services-and-ports)
- [Technology stack](#technology-stack)
- [Repository structure](#repository-structure)
- [Prerequisites](#prerequisites)
- [Run locally without Docker](#run-locally-without-docker)
- [Deploy the complete application with Minikube](#deploy-the-complete-application-with-minikube)
- [Kubernetes utility commands](#kubernetes-utility-commands)
- [API reference](#api-reference)
- [Authentication and JWT](#authentication-and-jwt)
- [Service-to-service communication](#service-to-service-communication)
- [RabbitMQ and event processing](#rabbitmq-and-event-processing)
- [Database layout](#database-layout)
- [Configuration reference](#configuration-reference)
- [Demonstrating resilience and service isolation](#demonstrating-resilience-and-service-isolation)
- [Troubleshooting](#troubleshooting)
- [Known limitations](#known-limitations)
- [Security notes](#security-notes)

---

## Project overview

PeerSphere is divided into independently deployable services. Each service owns its application responsibilities and its own PostgreSQL database.

| Capability | Responsible service | Description |
|---|---|---|
| Registration, login, profiles and roles | Identity Service | Manages accounts, user profiles, roles, access tokens and the public signing key |
| Subjects, questions, answers and classes | Learning Service | Supports academic questions, answers, voting, accepted answers, classes and enrolments |
| Communities, posts, events and mentorship | Community Service | Supports community membership, discussions, events, RSVPs and mentorship requests |
| Points, rankings, badges and volunteering | Contribution Service | Processes activity events, maintains contribution history and leaderboard data |
| Single API entry point and token enforcement | API Gateway | Routes client requests to the appropriate service and validates JWTs |

The system uses synchronous communication when a service needs an immediate response from another service. It uses asynchronous messaging for activities that can be processed in the background, such as awarding contribution points.

## Architecture

```text
                         Client / Frontend
                                |
                                | HTTP + Bearer JWT
                                v
                      +---------------------+
                      |      API Gateway    |
                      |       :8080         |
                      +---------------------+
                         |       |       |
             +-----------+       |       +------------------+
             |                   |                          |
             v                   v                          v
     +---------------+   +---------------+          +----------------+
     | Identity      |   | Learning      |          | Community      |
     | Service       |   | Service       |          | Service        |
     | :8081         |   | :8082         |          | :8083          |
     +---------------+   +---------------+          +----------------+
             |                   |                          |
             v                   v                          v
       identity_db          learning_db                community_db
             |                   |                          |
             |                   +------------+-------------+
             |                                |
             |                                | Outbox events
             |                                v
             |                         +-------------+
             |                         |  RabbitMQ   |
             |                         |  :5672      |
             |                         +-------------+
             |                                |
             |                                | Asynchronous events
             |                                v
             |                       +------------------+
             |                       | Contribution     |
             |                       | Service :8084    |
             |                       +------------------+
             |                                |
             |                                v
             |                         contribution_db
             |
             +---- JWKS public key endpoint
```

**Important architecture details**

- The API Gateway is the client-facing entry point. In the Kubernetes deployment it is exposed through a `NodePort` Service.
- Identity Service issues signed JWT access tokens and publishes its public key through the JWKS endpoint.
- The Gateway validates incoming JWTs. Protected application services also validate tokens according to their own security configuration.
- Community Service makes a synchronous request to Identity Service when it needs to validate mentor information.
- Learning and Community publish domain events. Contribution Service consumes relevant events asynchronously and awards points.
- Each application service connects to its own database. The PostgreSQL server is shared infrastructure, but the application databases and database users are separate.
- Eureka/Discovery Server is optional. The current deployment uses fixed service URLs and has Eureka disabled.

## Services and ports

| Component | Project directory | Local port | Kubernetes Service | Database |
|---|---|---:|---|---|
| API Gateway | `api-gateway/` | 8080 | `api-gateway` | — |
| Identity Service | `identity-service/` | 8081 | `identity-service` | `identity_db` |
| Learning Service | `learning-service/` | 8082 | `learning-service` | `learning_db` |
| Community Service | `community-service/` | 8083 | `community-service` | `community_db` |
| Contribution Service | `contribution-service/` | 8084 | `contribution-service` | `contribution_db` |
| PostgreSQL | `k8s/postgres.yaml` | 5432 | `postgres` | Four application databases |
| RabbitMQ | `k8s/rabbitmq.yaml` | 5672 | `rabbitmq` | Broker data |
| RabbitMQ Management UI | RabbitMQ management plugin | 15672 | `rabbitmq` | — |
| Discovery Server | optional module | 8761 | Not deployed by default | — |

## Technology stack

The project configuration identifies the following technologies:

- **Language:** Java 21
- **Application framework:** Spring Boot 4.2.0
- **Service framework:** Spring Cloud 2026.0.0
- **Build:** Maven 3.9+
- **Relational database:** PostgreSQL
- **Message broker:** RabbitMQ
- **Containerization:** Docker
- **Orchestration:** Kubernetes / Minikube
- **Authentication:** RSA-signed JWT and JWKS public-key discovery
- **Service discovery:** Eureka client is present but disabled by default

Version numbers above describe the project configuration and may need to be matched when changing dependencies or build environments.

## Repository structure

```text
PeerSphere/
├── api-gateway/
│   ├── src/
│   ├── Dockerfile
│   ├── .dockerignore
│   └── pom.xml
├── identity-service/
│   ├── src/
│   ├── Dockerfile
│   ├── .dockerignore
│   └── pom.xml
├── learning-service/
│   ├── src/
│   ├── Dockerfile
│   ├── .dockerignore
│   └── pom.xml
├── community-service/
│   ├── src/
│   ├── Dockerfile
│   ├── .dockerignore
│   └── pom.xml
├── contribution-service/
│   ├── src/
│   ├── Dockerfile
│   ├── .dockerignore
│   └── pom.xml
├── k8s/
│   ├── api-gateway.yaml
│   ├── identity-service.yaml
│   ├── learning-service.yaml
│   ├── community-service.yaml
│   ├── contribution-service.yaml
│   ├── postgres.yaml
│   ├── postgres-init.sh
│   └── rabbitmq.yaml
├── docker-compose.yml
├── .gitignore
└── README.md
```

The `docker-compose.yml` currently covers the Identity Service only; it is not a full-stack deployment. Use the Minikube instructions below to deploy all application services and infrastructure together.

---

## Prerequisites

### For local development

Install:

- JDK 21
- Maven 3.9 or later
- PostgreSQL
- RabbitMQ (needed for asynchronous contribution processing)

### For Minikube deployment

Install and configure:

- Docker Desktop (Windows/macOS) or Docker Engine (Linux)
- Minikube
- `kubectl`
- OpenSSL
- Git

For Windows, use PowerShell. For Linux and macOS, use a Bash-compatible terminal. Docker must be running before starting Minikube with the Docker driver.

Check the installed tools:

```text
java -version
mvn -version
docker --version
kubectl version --client
minikube version
openssl version
```

---

## Run locally without Docker

This option runs the Spring Boot applications directly on your computer. It requires JDK 21, Maven 3.9+, PostgreSQL and (for event processing) RabbitMQ.

### 1. Get the source code

Clone the repository:

```bash
git clone https://github.com/mohammed-thaqee/PeerSphere.git
cd PeerSphere
```

Or download the repository ZIP, extract it, and open a terminal in the extracted `PeerSphere` directory.

### 2. Run tests

The following service test commands do not require a running application database unless a particular test is configured to use one:

```bash
mvn -f identity-service/pom.xml test
mvn -f learning-service/pom.xml test
mvn -f community-service/pom.xml test
mvn -f contribution-service/pom.xml test
```

### 3. Create PostgreSQL users and databases

Open a PostgreSQL shell as an administrator:

```bash
psql -U postgres
```

Run the following SQL. Replace `change-me` with a password you choose. Use the same password for all four service users if you want to use the shared `DB_PASSWORD` environment variable shown below.

```sql
CREATE USER identity WITH PASSWORD 'change-me';
CREATE DATABASE identity_db OWNER identity;

CREATE USER learning WITH PASSWORD 'change-me';
CREATE DATABASE learning_db OWNER learning;

CREATE USER community WITH PASSWORD 'change-me';
CREATE DATABASE community_db OWNER community;

CREATE USER contribution WITH PASSWORD 'change-me';
CREATE DATABASE contribution_db OWNER contribution;
```

Exit `psql`:

```sql
\q
```

If the users or databases already exist, do not run the corresponding `CREATE` statements again.

### 4. Configure the database password and start the services

Start each service in its own terminal. Start Identity Service first because other services use its token/JWKS functionality and Community uses it for mentor validation.

**Windows (PowerShell)** — run each block in a separate terminal opened at the project root:

```powershell
cd .\identity-service
$env:DB_PASSWORD = "change-me"
mvn spring-boot:run
```

```powershell
cd .\learning-service
$env:DB_PASSWORD = "change-me"
mvn spring-boot:run
```

```powershell
cd .\community-service
$env:DB_PASSWORD = "change-me"
mvn spring-boot:run
```

```powershell
cd .\contribution-service
$env:DB_PASSWORD = "change-me"
mvn spring-boot:run
```

**Linux / macOS (Bash)** — run each block in a separate terminal opened at the project root:

```bash
cd identity-service
DB_PASSWORD=change-me mvn spring-boot:run
```

```bash
cd learning-service
DB_PASSWORD=change-me mvn spring-boot:run
```

```bash
cd community-service
DB_PASSWORD=change-me mvn spring-boot:run
```

```bash
cd contribution-service
DB_PASSWORD=change-me mvn spring-boot:run
```

To bootstrap an administrator account, configure `ADMIN_EMAIL` and `ADMIN_PASSWORD` for Identity Service. The documented requirement for `ADMIN_PASSWORD` is at least 12 characters. Student registration uses the `college.edu` email domain by default; change `STUDENT_EMAIL_DOMAIN` if your environment uses another domain.

### 5. Check service health

Open these URLs:

| Service | Health URL |
|---|---|
| Identity | `http://localhost:8081/actuator/health` |
| Learning | `http://localhost:8082/actuator/health` |
| Community | `http://localhost:8083/actuator/health` |
| Contribution | `http://localhost:8084/actuator/health` |

The API Gateway can be run from its own project directory after the four services are available:

```bash
cd api-gateway
mvn spring-boot:run
```

Gateway health:

```text
http://localhost:8080/actuator/health
```

---

## Deploy the complete application with Minikube

This procedure deploys PostgreSQL, RabbitMQ, the four domain services and the API Gateway into a local Minikube cluster.

> **Run all commands from the repository root**, unless a step explicitly says otherwise. Create the Kubernetes Secrets and ConfigMap before applying the workloads that reference them.

### 1. Start Minikube

**Windows (PowerShell):**

```powershell
minikube start --driver=docker --cpus=4 --memory=6144
minikube addons enable metrics-server
kubectl create namespace peersphere
```

**Linux / macOS (Bash):**

```bash
minikube start --driver=docker --cpus=4 --memory=6144
minikube addons enable metrics-server
kubectl create namespace peersphere
```

If the namespace already exists, Kubernetes reports that it already exists; continue with the next step.

Verify the cluster:

```bash
kubectl get nodes
kubectl cluster-info
```

### 2. Create the database and RabbitMQ Secret

All Kubernetes application manifests refer to a Secret named `peersphere-secrets`, with a key named `db-password`. PostgreSQL uses it for its administrator password and initialization script. The four application databases and RabbitMQ also use this password in the current manifests.

**Windows (PowerShell):**

```powershell
kubectl create secret generic peersphere-secrets `
  --namespace peersphere `
  --from-literal=db-password="YOUR_STRONG_PASSWORD"
```

**Linux / macOS (Bash):**

```bash
kubectl create secret generic peersphere-secrets \
  --namespace peersphere \
  --from-literal=db-password='YOUR_STRONG_PASSWORD'
```

Replace the placeholder with a strong password. Do not commit the password or a generated Secret YAML file to Git.

If you need to recreate the Secret, delete the old Secret first or use an apply-based Secret workflow. Do not put real credentials in source-controlled manifests.

### 3. Generate persistent JWT signing keys

Identity Service signs JWTs with an RSA private key. The Kubernetes manifest mounts the key files from a Secret named `identity-jwt-keys`. Generate a key pair for your own environment.

**Windows (PowerShell):**

```powershell
New-Item -ItemType Directory -Force .\jwt-keys

openssl genpkey -algorithm RSA `
  -pkeyopt rsa_keygen_bits:2048 `
  -out .\jwt-keys\private.pem

openssl pkey -in .\jwt-keys\private.pem `
  -pubout `
  -out .\jwt-keys\public.pem
```

Create the Kubernetes Secret:

```powershell
kubectl create secret generic identity-jwt-keys `
  --namespace peersphere `
  --from-file=private.pem=.\jwt-keys\private.pem `
  --from-file=public.pem=.\jwt-keys\public.pem
```

**Linux / macOS (Bash):**

```bash
mkdir -p jwt-keys

openssl genpkey -algorithm RSA \
  -pkeyopt rsa_keygen_bits:2048 \
  -out jwt-keys/private.pem

openssl pkey -in jwt-keys/private.pem \
  -pubout \
  -out jwt-keys/public.pem
```

Create the Kubernetes Secret:

```bash
kubectl create secret generic identity-jwt-keys \
  --namespace peersphere \
  --from-file=private.pem=jwt-keys/private.pem \
  --from-file=public.pem=jwt-keys/public.pem
```

**Keep `jwt-keys/` private.** The repository `.gitignore` excludes the directory and PEM files. Never commit the private key. Each developer should generate their own key pair; tokens issued by one environment will not automatically be valid in another environment with a different signing key.

### 4. Create the PostgreSQL initialization ConfigMap

PostgreSQL mounts `k8s/postgres-init.sh` into its initialization directory. Create the ConfigMap before deploying PostgreSQL.

**Windows (PowerShell):**

```powershell
kubectl create configmap postgres-init `
  --namespace peersphere `
  --from-file=postgres-init.sh=.\k8s\postgres-init.sh
```

**Linux / macOS (Bash):**

```bash
kubectl create configmap postgres-init \
  --namespace peersphere \
  --from-file=postgres-init.sh=k8s/postgres-init.sh
```

The initialization script creates the four application database roles and databases when the PostgreSQL data directory is initialized for the first time.

### 5. Deploy PostgreSQL and RabbitMQ

Apply the infrastructure manifests:

```bash
kubectl apply -f k8s/postgres.yaml
kubectl apply -f k8s/rabbitmq.yaml
```

Wait for both deployments to become ready:

```bash
kubectl rollout status deployment/postgres -n peersphere
kubectl rollout status deployment/rabbitmq -n peersphere
```

Check the pods and storage claims:

```bash
kubectl get pods -n peersphere
kubectl get pvc -n peersphere
```

The manifests create persistent volume claims for PostgreSQL (5 GiB) and RabbitMQ (1 GiB). Minikube's default storage provisioner should bind these claims.

### 6. Build the application Docker images

Build from the repository root. The image tags must match the tags in the Kubernetes manifests.

**Windows (PowerShell):**

```powershell
docker build -t peersphere-identity:1.0 .\identity-service
docker build -t peersphere-learning:1.0 .\learning-service
docker build -t peersphere-community:1.0 .\community-service
docker build -t peersphere-contribution:1.0 .\contribution-service
docker build -t peersphere-gateway:1.1 .\api-gateway
```

**Linux / macOS (Bash):**

```bash
docker build -t peersphere-identity:1.0 ./identity-service
docker build -t peersphere-learning:1.0 ./learning-service
docker build -t peersphere-community:1.0 ./community-service
docker build -t peersphere-contribution:1.0 ./contribution-service
docker build -t peersphere-gateway:1.1 ./api-gateway
```

### 7. Load the images into Minikube

The Kubernetes manifests use `imagePullPolicy: Never`, so the images must be available inside Minikube's container runtime.

**All operating systems:**

```bash
minikube image load peersphere-identity:1.0
minikube image load peersphere-learning:1.0
minikube image load peersphere-community:1.0
minikube image load peersphere-contribution:1.0
minikube image load peersphere-gateway:1.1
```

### 8. Deploy the application services

Deploy Identity Service first:

```bash
kubectl apply -f k8s/identity-service.yaml
kubectl rollout status deployment/identity-service -n peersphere
```

Then deploy the remaining services and Gateway:

```bash
kubectl apply -f k8s/learning-service.yaml
kubectl apply -f k8s/community-service.yaml
kubectl apply -f k8s/contribution-service.yaml
kubectl apply -f k8s/api-gateway.yaml
```

Wait for each deployment:

```bash
kubectl rollout status deployment/learning-service -n peersphere
kubectl rollout status deployment/community-service -n peersphere
kubectl rollout status deployment/contribution-service -n peersphere
kubectl rollout status deployment/api-gateway -n peersphere
```

Check all pods:

```bash
kubectl get pods -n peersphere
```

Wait until the application pods show `Running` and their containers are ready (for example, `1/1`).

### 9. Access the API Gateway

Get the Gateway URL:

```bash
minikube service api-gateway -n peersphere --url
```

Use the URL returned by Minikube as the API base URL. The URL/port can vary by local Minikube environment.

Alternatively, use port forwarding in a separate terminal:

```bash
kubectl port-forward svc/api-gateway 8080:8080 -n peersphere
```

Keep that terminal running and use:

```text
http://localhost:8080
```

Check Gateway health:

```text
GET /actuator/health
```

Expected health response should indicate that the Gateway application is up.

### 10. Verify authentication through the Gateway

Register a user using the Gateway base URL:

```http
POST /api/auth/register
Content-Type: application/json
```

Example request body:

```json
{
  "email": "student@college.edu",
  "password": "UseYourOwnPassword123!",
  "fullName": "Demo Student",
  "accountType": "STUDENT"
}
```

The default student email domain is `college.edu`, unless `STUDENT_EMAIL_DOMAIN` has been changed.

Log in:

```http
POST /api/auth/login
Content-Type: application/json
```

Example request body:

```json
{
  "email": "student@college.edu",
  "password": "UseYourOwnPassword123!"
}
```

Use the access token returned by login for protected routes:

```text
Authorization: Bearer <ACCESS_TOKEN>
```

For example:

```http
GET /api/subjects
Authorization: Bearer <ACCESS_TOKEN>
```

A request to a protected endpoint without a valid token should return `401 Unauthorized`. The Gateway exposes the authentication endpoints and validates tokens for protected routes.

### 11. Verify the deployment

```bash
kubectl get all -n peersphere
kubectl get pvc -n peersphere
kubectl get secrets -n peersphere
kubectl get configmaps -n peersphere
```

Check Gateway health through the URL from Step 9. Also test a protected endpoint with a valid access token.

---

## Kubernetes utility commands

The following `kubectl` commands work in Windows PowerShell, Linux and macOS unless a path or shell-specific command is explicitly shown.

### View resources

```bash
# All pods in the project namespace
kubectl get pods -n peersphere

# Watch pod status continuously
kubectl get pods -n peersphere -w

# Services and their cluster IPs/ports
kubectl get services -n peersphere

# Deployments and replica counts
kubectl get deployments -n peersphere

# Persistent volume claims
kubectl get pvc -n peersphere

# All common namespaced resources
kubectl get all -n peersphere

# ConfigMaps and Secrets (names/metadata, not decoded values)
kubectl get configmaps -n peersphere
kubectl get secrets -n peersphere
```

### Apply or update manifests

```bash
# Apply one manifest
kubectl apply -f k8s/api-gateway.yaml

# Apply a selected service manifest
kubectl apply -f k8s/identity-service.yaml

# Re-apply infrastructure manifests
kubectl apply -f k8s/postgres.yaml
kubectl apply -f k8s/rabbitmq.yaml

# Restart a deployment after a configuration/image change
kubectl rollout restart deployment/api-gateway -n peersphere

# Check rollout status
kubectl rollout status deployment/api-gateway -n peersphere

# View rollout history
kubectl rollout history deployment/api-gateway -n peersphere

# Undo the previous rollout
kubectl rollout undo deployment/api-gateway -n peersphere
```

### View logs

```bash
# Gateway
kubectl logs deployment/api-gateway -n peersphere

# Identity Service
kubectl logs deployment/identity-service -n peersphere

# Learning Service
kubectl logs deployment/learning-service -n peersphere

# Community Service
kubectl logs deployment/community-service -n peersphere

# Contribution Service
kubectl logs deployment/contribution-service -n peersphere

# PostgreSQL
kubectl logs deployment/postgres -n peersphere

# RabbitMQ
kubectl logs deployment/rabbitmq -n peersphere
```

Follow logs continuously:

```bash
kubectl logs -f deployment/community-service -n peersphere
```

View logs from the previous container instance after a restart or crash:

```bash
kubectl logs deployment/community-service -n peersphere --previous
```

If a deployment has multiple replicas and you need a specific container instance, first find its pod name using `kubectl get pods -n peersphere`, then use:

```bash
kubectl logs <POD_NAME> -n peersphere
```

### Inspect and debug resources

```bash
# Describe a pod
kubectl describe pod <POD_NAME> -n peersphere

# Describe a deployment
kubectl describe deployment learning-service -n peersphere

# Describe a Service
kubectl describe service api-gateway -n peersphere

# Recent namespace events, oldest first
kubectl get events -n peersphere --sort-by=.metadata.creationTimestamp

# Resource usage (requires Metrics Server)
kubectl top pods -n peersphere
kubectl top nodes
```

Open a shell inside a container:

```bash
kubectl exec -it deployment/postgres -n peersphere -- sh
```

For application containers, use the deployment name in the same way if the image includes a shell:

```bash
kubectl exec -it deployment/identity-service -n peersphere -- sh
```

### Inspect PostgreSQL and service data

Connect to the PostgreSQL server:

```bash
kubectl exec -it deployment/postgres -n peersphere -- psql -U postgres -d postgres
```

Inside the PostgreSQL prompt:

```sql
-- List databases
\l

-- Connect to Identity database
\c identity_db

-- Connect to Learning database
\c learning_db

-- Connect to Community database
\c community_db

-- Connect to Contribution database
\c contribution_db

-- List tables in the current database
\dt

-- Describe a table
\d table_name

-- Read a few rows
SELECT * FROM table_name LIMIT 10;

-- Exit
\q
```

Each service has a separate database and application user:

| Service | Database | Database user |
|---|---|---|
| Identity | `identity_db` | `identity` |
| Learning | `learning_db` | `learning` |
| Community | `community_db` | `community` |
| Contribution | `contribution_db` | `contribution` |

To inspect data for a particular service, connect to that service's database and list its tables using `\dt`. Use `\d table_name` to inspect a table's columns, then query the rows you need.

### Access the services locally with port forwarding

Port-forwarding is useful when you want to call an individual service directly for debugging. Run each command in a separate terminal and keep the terminal open.

```bash
# API Gateway
kubectl port-forward svc/api-gateway 8080:8080 -n peersphere

# Identity Service
kubectl port-forward svc/identity-service 8081:8081 -n peersphere

# Learning Service
kubectl port-forward svc/learning-service 8082:8082 -n peersphere

# Community Service
kubectl port-forward svc/community-service 8083:8083 -n peersphere

# Contribution Service
kubectl port-forward svc/contribution-service 8084:8084 -n peersphere

# PostgreSQL (for a local database client)
kubectl port-forward svc/postgres 5432:5432 -n peersphere

# RabbitMQ management interface
kubectl port-forward svc/rabbitmq 15672:15672 -n peersphere
```

With Gateway port-forwarding active, use `http://localhost:8080`. For RabbitMQ Management, use `http://localhost:15672`; the Kubernetes deployment uses the `peersphere` username and the password stored in `peersphere-secrets`.

### Scale services

```bash
# Scale Learning Service down to zero replicas
kubectl scale deployment learning-service --replicas=0 -n peersphere

# Restore Learning Service
kubectl scale deployment learning-service --replicas=1 -n peersphere

# Check current replicas
kubectl get deployments -n peersphere
```

### Update an application image

After rebuilding an image, load it into Minikube and update the deployment image. Example for Gateway:

```bash
docker build -t peersphere-gateway:1.1 ./api-gateway
minikube image load peersphere-gateway:1.1
kubectl set image deployment/api-gateway api-gateway=peersphere-gateway:1.1 -n peersphere
kubectl rollout status deployment/api-gateway -n peersphere
```

If the image tag in a Kubernetes YAML manifest changes, update the manifest too and apply it:

```bash
kubectl apply -f k8s/api-gateway.yaml
```

### Clean up

Delete the PeerSphere namespace and its namespaced resources:

```bash
kubectl delete namespace peersphere
```

This deletes the deployments, Services, Secrets, ConfigMaps and namespaced PVCs in that namespace. Depending on the Minikube storage provisioner and PV reclaim policy, persistent volume data may also be deleted. Stop Minikube when finished:

```bash
minikube stop
```

---

## API reference

The following routes are exposed by the application services. When using the deployed system, send requests through the API Gateway unless you are intentionally testing a service directly. Protected routes require an access token.

### Identity Service API (port 8081)

| Method | Path | Access | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | Public | Register as `STUDENT` or `ALUMNI` |
| POST | `/api/auth/login` | Public | Obtain an access token |
| GET | `/api/users/me` | Signed in | Get your account and profile |
| PUT | `/api/users/me/profile` | Signed in | Replace your profile |
| PUT | `/api/users/me/password` | Signed in | Change your password |
| GET | `/api/users/{id}` | Signed in | Get another member's profile |
| GET | `/api/users/mentors?q=&department=&skill=&page=` | Signed in | Find members willing to mentor; skill matching is exact |
| GET | `/api/admin/users?status=PENDING_VERIFICATION` | Admin | List accounts (20 per page) |
| PUT | `/api/admin/users/{id}/status` | Admin | Approve or suspend an account |
| PUT | `/api/admin/users/{id}/roles` | Admin | Set account roles |
| GET | `/.well-known/jwks.json` | Public | Publish public key information for JWT verification |
| GET | `/actuator/health` | Public | Health check |

Example registration and login requests (use the direct Identity port when running locally without Gateway):

```bash
curl -i -X POST http://localhost:8081/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"asha@college.edu","password":"password123","fullName":"Asha","accountType":"STUDENT"}'

curl -i -X POST http://localhost:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"asha@college.edu","password":"password123"}'
```

Use the access token returned by login:

```bash
curl -i http://localhost:8081/api/users/me \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

### Learning Service API (port 8082)

All routes require `Authorization: Bearer <token>`.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/subjects` | List subjects (six are preloaded) |
| POST | `/api/subjects` | Add a subject (admin or coordinator) |
| POST | `/api/questions` | Ask a question |
| GET | `/api/questions?q=&subjectId=&topic=&solved=&sort=&page=` | Search questions; sort can be `RECENT`, `ACTIVE` or `POPULAR` |
| GET | `/api/questions/{id}` | Get a question and its answers |
| POST | `/api/questions/{id}/answers` | Answer a question |
| PUT / DELETE | `/api/answers/{id}/vote` | Add or remove your upvote |
| POST | `/api/answers/{id}/accept` | Accept an answer (question asker only) |
| POST | `/api/classes` | Create a class |
| GET | `/api/classes?subjectId=&status=&view=&page=` | Browse classes; view can be `ALL`, `TEACHING` or `ENROLLED` |
| GET | `/api/classes/{id}` | Get class details |
| PUT / DELETE | `/api/classes/{id}/enrollment` | Enrol or withdraw |
| GET | `/api/classes/{id}/enrollments` | View roster (instructor or admin) |
| POST | `/api/classes/{id}/complete` | Mark a class completed (instructor) |
| POST | `/api/classes/{id}/cancel` | Cancel a class (instructor or admin) |

Example:

```bash
curl http://localhost:8082/api/subjects \
  -H "Authorization: Bearer <ACCESS_TOKEN>"

curl -X POST http://localhost:8082/api/questions \
  -H "Authorization: Bearer <ACCESS_TOKEN>" \
  -H 'Content-Type: application/json' \
  -d '{"subjectId":"00000000-0000-0000-0000-000000000001","title":"What is a heap?","body":"Please explain."}'
```

**Learning Service rules**

- A user cannot upvote or accept their own answer.
- An accepted answer cannot be changed.
- Meeting links (HTTPS) are shown only to the instructor and enrolled students.
- Enrolment closes when the class starts.
- A class can be completed only after its scheduled end and with at least one enrolled student.
- Date/time values use ISO 8601, for example `2026-12-10T17:00:00+05:30`.

**Learning Service events**

`AnswerAccepted` and `ClassCompleted` are saved to the service's `outbox_events` table and sent to RabbitMQ. If the broker is unavailable, events remain in the outbox until they can be sent.

### Community Service API (port 8083)

All routes require `Authorization: Bearer <token>`.

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/communities` | Create a community; creator becomes owner |
| GET | `/api/communities?q=&category=&mine=&page=` | Search communities |
| GET | `/api/communities/{id}` | Get details and your membership role |
| PUT / DELETE | `/api/communities/{id}/membership` | Join or leave a community |
| GET | `/api/communities/{id}/members` | List members (members only) |
| PUT | `/api/communities/{id}/members/{userId}/role` | Set `MODERATOR` or `MEMBER` (owner) |
| DELETE | `/api/communities/{id}/members/{userId}` | Remove a member (owner or moderator) |
| POST / GET | `/api/communities/{id}/posts` | Create or list posts (members only; `type=ANNOUNCEMENT` for staff) |
| GET / DELETE | `/api/posts/{id}` | Read a post with comments, or delete it |
| POST | `/api/posts/{id}/comments` | Add a comment |
| DELETE | `/api/comments/{id}` | Delete a comment (author or staff) |
| POST / GET | `/api/communities/{id}/events` | Create (staff) or list events |
| GET | `/api/events/{id}` | Get event details |
| PUT / DELETE | `/api/events/{id}/rsvp` | Register or unregister for an event |
| POST | `/api/events/{id}/complete` | Mark an event completed (organizer) |
| POST | `/api/events/{id}/cancel` | Cancel an event (organizer or staff) |
| POST | `/api/mentorship/requests` | Request mentorship (`mentorId`, `message`) |
| GET | `/api/mentorship/requests?view=INCOMING\|OUTGOING&status=` | List incoming or outgoing requests |
| POST | `/api/mentorship/requests/{id}/accept` | Accept a mentorship request |
| POST | `/api/mentorship/requests/{id}/decline` | Decline a mentorship request |
| POST | `/api/mentorship/requests/{id}/cancel` | Cancel a pending request (mentee) |
| POST | `/api/mentorship/requests/{id}/complete` | Confirm mentorship completion (mentee) |

**Typical mentorship flow**

1. A mentor updates their Identity profile with `willingToMentor: true` and skills using `PUT /api/users/me/profile`.
2. A student searches for mentors using `GET /api/users/mentors?skill=Java`.
3. The student sends a mentorship request to Community Service.
4. Community Service synchronously calls Identity Service to validate the mentor's profile.
5. The mentor accepts the request.
6. After the session, the mentee confirms completion.
7. Community Service publishes a `MentorshipCompleted` event. Contribution Service consumes the event and awards points.

**Community Service rules**

- Posts, comments, events and member lists are visible only to community members, subject to the route's access rules.
- The owner cannot leave their own community. Ownership transfer is not currently supported.
- The mentor receives the mentorship-completion event only after the mentee confirms completion.
- An event can be completed only by its organizer, after its scheduled end, and with at least one RSVP.
- The mentorship request flow needs Identity Service to be running because Community validates the mentor synchronously.

**Community Service events**

`MentorshipCompleted` and `CommunityEventCompleted` are saved to the Community Service `outbox_events` table and sent to RabbitMQ. Events wait in the outbox while the broker is unavailable.

### Contribution Service API (port 8084)

All routes require `Authorization: Bearer <token>` unless stated otherwise.

| Method | Path | Access | Purpose |
|---|---|---|---|
| GET | `/api/contributions/me` | Signed in | Points, rank, counts and badges |
| GET | `/api/contributions/users/{id}` | Signed in | Another member's contribution profile |
| GET | `/api/contributions/me/history?page=` | Signed in | Point transaction history |
| GET | `/api/leaderboard?page=` | Signed in | Leaderboard; equal points share a rank |
| GET | `/api/admin/point-rules` | Admin | View current point rules |
| PUT | `/api/admin/point-rules/{eventType}` | Admin | Change points and daily limit |
| POST | `/api/volunteering/opportunities` | Coordinator or admin | Publish a volunteering opportunity |
| GET | `/api/volunteering/opportunities?status=&page=` | Signed in | Browse opportunities |
| GET | `/api/volunteering/opportunities/{id}` | Signed in | Get details and your registration |
| POST | `/api/volunteering/opportunities/{id}/cancel` | Coordinator or admin | Stop sign-ups |
| PUT / DELETE | `/api/volunteering/opportunities/{id}/registration` | Signed in | Register or withdraw before it starts |
| POST | `/api/volunteering/opportunities/{id}/registration/submit` | Signed in | Submit volunteering minutes and a note |
| GET | `/api/volunteering/registrations/mine` | Signed in | List your registrations |
| GET | `/api/volunteering/opportunities/{id}/registrations?status=` | Coordinator or admin | List registrations |
| POST | `/api/volunteering/registrations/{id}/approve` | Coordinator or admin | Approve submitted hours; optional approved minutes |
| POST | `/api/volunteering/registrations/{id}/reject` | Coordinator or admin | Reject with a comment |

Example volunteering submission body:

```json
{
  "minutes": 90,
  "note": "Helped organize the campus library"
}
```

Example approval body:

```json
{
  "approvedMinutes": 60
}
```

Example rejection body:

```json
{
  "comment": "Please provide a clearer activity report."
}
```

**Contribution point rules**

The following defaults are documented in the project:

| Activity | Points | Daily limit per user (UTC) |
|---|---:|---:|
| Answer accepted | 10 | 10 awards |
| Class completed (instructor) | 20 | 3 |
| Mentorship completed (mentor) | 15 | 5 |
| Community event completed (organizer) | 25 | 2 |
| Approved volunteering | 5 per verified hour (rounded down) | No daily limit |

Activity beyond a daily limit is recorded with zero points. Posting an answer does not itself award points; points are awarded after the asker accepts the answer. Each activity is rewarded once, even if its message is delivered more than once.

**Badges**

The documented badge milestones include:

- First accepted answer
- 10 accepted answers
- First class
- 5 classes
- First mentorship
- 5 mentorships
- First community event
- 10 verified volunteering hours
- 100 points
- 500 points

**Volunteering rules**

- A user cannot approve their own volunteering hours.
- Only the coordinator who published an opportunity (or an admin) can approve or reject its hours.
- Hours can be submitted only after the opportunity starts and cannot exceed its duration.
- The approver may approve fewer minutes than the user submitted.
- Coordinator and admin roles are granted by an admin in Identity Service.
- Roles are included in the token, so a role change takes effect for the user on their next login.

### API Gateway (port 8080)

The API Gateway is the client-facing entry point. It routes API requests to the corresponding service and applies JWT authentication to protected routes. The current Gateway configuration uses the following route ownership:

| Path prefix | Destination |
|---|---|
| `/api/auth`, `/api/users`, `/api/admin/users`, `/.well-known` | Identity Service (`8081`) |
| `/api/subjects`, `/api/classes`, `/api/questions`, `/api/answers` | Learning Service (`8082`) |
| `/api/communities`, `/api/mentorship`, `/api/posts`, `/api/comments`, `/api/events` | Community Service (`8083`) |
| `/api/contributions`, `/api/leaderboard`, `/api/admin/point-rules`, `/api/volunteering` | Contribution Service (`8084`) |

Gateway health:

```text
http://localhost:8080/actuator/health
```

When running locally, the allowed browser origins are configured using `CORS_ALLOWED_ORIGINS` (default: localhost ports `5173` and `3000`). The downstream service URLs can be configured using `IDENTITY_URL`, `LEARNING_URL`, `COMMUNITY_URL` and `CONTRIBUTION_URL`.

### Discovery Server (optional, port 8761)

A Eureka Discovery Server module is available. Eureka clients are disabled by default (`EUREKA_ENABLED=false`), and the Gateway uses fixed service URLs. The default Minikube deployment does not deploy a Discovery Server. Enable Eureka only when a Discovery Server is available and the services are configured to use it.

---

## Authentication and JWT

- Identity Service issues RS256-signed JWT access tokens.
- The documented access-token lifetime is 60 minutes.
- The token claims include `sub` (user ID), `email`, `roles`, `iss`, `iat`, `exp` and `jti`.
- Identity Service publishes the public signing key at `/.well-known/jwks.json`.
- The API Gateway uses the JWKS endpoint to validate access tokens.
- Protected endpoints require `Authorization: Bearer <ACCESS_TOKEN>`.
- The Kubernetes deployment mounts a persistent key pair into Identity Service using the `identity-jwt-keys` Secret.
- If Identity Service starts without configured key files, it can generate a new key pair. A newly generated key pair changes the signing key, so tokens signed by a previous key will no longer validate. Use persistent keys for stable deployments.

Generate a local RSA key pair with OpenSSL:

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem
openssl pkey -in private.pem -pubout -out public.pem
```

Set `JWT_PRIVATE_KEY_PATH` and `JWT_PUBLIC_KEY_PATH` to the corresponding file paths when configuring a persistent key pair.

---

## Service-to-service communication

### Synchronous communication

Community Service validates a mentor by calling Identity Service before creating the mentorship request. The call uses the Identity Service profile endpoint and forwards the caller's bearer token. Because the response is needed to complete the request, this is synchronous communication.

Identity Service must be reachable for this mentor-validation flow to succeed. If Identity Service is unavailable, the mentorship request cannot complete its validation step.

### Asynchronous communication

Learning and Community publish domain events through RabbitMQ. Contribution Service consumes supported events and updates the relevant user's contribution records.

Examples of event types documented in the project:

- `AnswerAccepted`
- `ClassCompleted`
- `MentorshipCompleted`
- `CommunityEventCompleted`

The event-producing services save events in their own `outbox_events` table before sending them to RabbitMQ. This allows events to remain pending while the broker is unavailable and be retried later.

---

## RabbitMQ and event processing

RabbitMQ is used for asynchronous contribution processing.

| Setting | Kubernetes value |
|---|---|
| Service name | `rabbitmq` |
| AMQP port | `5672` |
| Management port | `15672` |
| Username | `peersphere` |
| Password | `peersphere-secrets` Secret, key `db-password` |
| Management image | `rabbitmq:3-management` |

Learning and Community save events in their own database outboxes and publish them to RabbitMQ. Contribution Service consumes events and awards points.

The documented queue names include:

- `contribution.events`
- `contribution.events.dlq` (dead-letter queue)

A message that cannot be processed after three attempts is routed to the dead-letter queue. Check the RabbitMQ Management UI when debugging event delivery.

### Access RabbitMQ Management UI in Minikube

Start port forwarding:

```bash
kubectl port-forward svc/rabbitmq 15672:15672 -n peersphere
```

Open:

```text
http://localhost:15672
```

Use username `peersphere` and the password supplied when creating `peersphere-secrets`.

### Local RabbitMQ installation

For Windows, install Erlang/OTP first, then install RabbitMQ Server using the official [RabbitMQ Windows installation guide](https://www.rabbitmq.com/docs/install-windows). The broker listens on port `5672` by default.

Check the broker from a RabbitMQ Command Prompt:

```text
rabbitmqctl.bat status
```

Enable the management plugin if needed:

```text
rabbitmq-plugins.bat enable rabbitmq_management
```

The local service configuration can use the default local broker credentials if configured accordingly. For another broker, configure `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME` and `RABBITMQ_PASSWORD`.

### Try the event-to-points flow

1. Register two users through Identity Service.
2. Use the first user's token to create a question in Learning Service.
3. Use the second user's token to answer the question.
4. As the question author, accept the answer using `POST /api/answers/{answerId}/accept`.
5. Allow RabbitMQ and Contribution Service to process the event.
6. Check the second user's contribution profile using `GET /api/contributions/me` and the leaderboard using `GET /api/leaderboard`.

A successful event-consumer log in Contribution Service should indicate that the event was processed and the award was applied.

---

## Database layout

PostgreSQL runs as shared database infrastructure, but each application service has its own database and database user.

| Application service | Database | Database user |
|---|---|---|
| Identity | `identity_db` | `identity` |
| Learning | `learning_db` | `learning` |
| Community | `community_db` | `community` |
| Contribution | `contribution_db` | `contribution` |

In Kubernetes, all four services connect to the PostgreSQL Service using the DNS name `postgres` and port `5432`. The database password is injected from the `peersphere-secrets` Secret.

PostgreSQL's initialization script creates the service roles and databases when the data directory is initialized for the first time. If a PVC already contains initialized PostgreSQL data, the container entrypoint does not rerun initialization scripts automatically.

---

## Configuration reference

The following environment variables are used by the deployment configuration and application setup described in this README. Defaults shown here are based on the documented configuration; check the service's `application.yml` for any additional application-specific settings.

| Variable | Used by | Purpose |
|---|---|---|
| `DB_URL` | Application services | JDBC URL for the service's own PostgreSQL database |
| `DB_USERNAME` | Application services | Database user for that service |
| `DB_PASSWORD` | Application services / PostgreSQL init | Database password supplied through a Secret in Kubernetes |
| `RABBITMQ_HOST` | Event-producing/consuming services | RabbitMQ hostname |
| `RABBITMQ_PORT` | Event-producing/consuming services | RabbitMQ AMQP port |
| `RABBITMQ_USERNAME` | Event-producing/consuming services | RabbitMQ username |
| `RABBITMQ_PASSWORD` | Event-producing/consuming services | RabbitMQ password |
| `JWT_ISSUER` | Identity, Gateway and resource services | Expected JWT issuer |
| `JWT_JWKS_URI` | Gateway and resource services | JWKS endpoint used for public-key verification |
| `JWT_PRIVATE_KEY_PATH` | Identity Service | RSA private key file path |
| `JWT_PUBLIC_KEY_PATH` | Identity Service | RSA public key file path |
| `STUDENT_EMAIL_DOMAIN` | Identity Service | Allowed student email domain |
| `ADMIN_EMAIL` | Identity Service | Optional bootstrap administrator email |
| `ADMIN_PASSWORD` | Identity Service | Optional bootstrap administrator password |
| `EUREKA_ENABLED` | Services | Enable/disable Eureka registration |
| `IDENTITY_URL` | API Gateway | Identity Service base URL |
| `LEARNING_URL` | API Gateway | Learning Service base URL |
| `COMMUNITY_URL` | API Gateway | Community Service base URL |
| `CONTRIBUTION_URL` | API Gateway | Contribution Service base URL |
| `CORS_ALLOWED_ORIGINS` | API Gateway | Allowed browser origins |

The Kubernetes manifests set the in-cluster service URLs and use Kubernetes Secret references for passwords and JWT key files.

---

## Demonstrating resilience and service isolation

The services run as independent Kubernetes Deployments. To demonstrate that one service can be scaled down while other services remain running, use Learning Service as an example.

Scale Learning Service to zero:

```bash
kubectl scale deployment learning-service --replicas=0 -n peersphere
```

Check the remaining pods:

```bash
kubectl get pods -n peersphere
```

Verify that Gateway health remains available through the Gateway URL and that Identity Service's JWKS endpoint remains reachable. This demonstrates that the other deployments remain running when Learning Service is stopped. Requests that specifically require Learning Service will not be served successfully while it is down.

Restore Learning Service:

```bash
kubectl scale deployment learning-service --replicas=1 -n peersphere
kubectl rollout status deployment/learning-service -n peersphere
```

---

## Troubleshooting

### Pod is stuck in `Pending`

Check the pod and PVC status:

```bash
kubectl describe pod <POD_NAME> -n peersphere
kubectl get pvc -n peersphere
kubectl get events -n peersphere --sort-by=.metadata.creationTimestamp
```

Check Minikube resources. The documented start command allocates 4 CPUs and 6 GiB memory; adjust these values if your machine cannot provide them.

### Pod is in `CrashLoopBackOff`

Inspect current and previous logs:

```bash
kubectl logs <POD_NAME> -n peersphere
kubectl logs <POD_NAME> -n peersphere --previous
kubectl describe pod <POD_NAME> -n peersphere
```

Check that the required Secrets and ConfigMap exist:

```bash
kubectl get secrets -n peersphere
kubectl get configmaps -n peersphere
```

### `CreateContainerConfigError` or missing Secret

The application manifests reference `peersphere-secrets` and Identity Service also references `identity-jwt-keys`. Ensure both Secrets exist in the `peersphere` namespace and contain the expected keys. PostgreSQL also requires the `postgres-init` ConfigMap.

### `ImagePullBackOff` or image not found

The manifests use `imagePullPolicy: Never`. Build each image with the exact tag in the manifest, then load it into Minikube:

```bash
minikube image load <IMAGE_NAME>:<TAG>
kubectl get pods -n peersphere
```

Check that the image tag in the manifest matches the loaded image.

### Gateway returns `401 Unauthorized`

A protected route requires a valid access token. Log in through `/api/auth/login`, copy the returned access token, and send it as:

```text
Authorization: Bearer <ACCESS_TOKEN>
```

Check the token issuer and Gateway JWKS configuration if a valid token is rejected. Confirm Identity Service is running and its JWKS endpoint is reachable from the Gateway.

### Gateway is healthy but a downstream route fails

Check the target service's pod, Service and logs:

```bash
kubectl get pods,services -n peersphere
kubectl logs deployment/<SERVICE_NAME> -n peersphere
```

Confirm the Gateway's configured service URL uses the Kubernetes Service DNS name and correct internal port.

### Mentorship request cannot be created

Community Service validates the mentor through Identity Service synchronously. Check Identity Service health and Community Service logs. A mentorship request cannot complete mentor validation if Identity Service is unavailable.

### Contribution points are not awarded

Check:

1. RabbitMQ pod status and logs.
2. Contribution Service logs.
3. The event-producing service's `outbox_events` table.
4. The RabbitMQ queues, including `contribution.events` and `contribution.events.dlq`.

Events remain in the producer's outbox while the broker is unavailable. Messages that fail processing repeatedly may be routed to the dead-letter queue.

### PostgreSQL databases or tables are missing

Check PostgreSQL logs and the PVC. Initialization scripts run only when PostgreSQL initializes an empty data directory. If the PVC already has initialized data, changing the ConfigMap alone does not rerun the initialization script.

---

## Known limitations

The following limitations are documented in the current application README and should be considered during testing and demonstration.

### Identity Service

- College email ownership is not verified; the service checks the configured domain but does not send an email OTP.
- There are no server-side logout or refresh-token endpoints. Clients log out by discarding the token.
- An old token can remain valid until expiry after suspension, role demotion or password change.
- Account lockout after repeated failures can be abused to lock another user out; rate limiting should be added at the Gateway.
- Password reset is not implemented.
- `UserRegistered` is associated with RabbitMQ in the project roadmap/current event notes.

### Learning Service

- Questions, answers and classes cannot currently be edited or deleted through the documented API.
- Attachments are links only; file upload is not implemented.
- Responses contain user IDs. Use Identity Service to retrieve profile details.
- A suspended user may continue using the service until their token expires.

### Community Service

- There is no separate alumni directory beyond mentor search.
- A suspended user may continue using the service until their token expires.
- Community points can be abused through fake accounts; contribution caps and validation can be strengthened.
- Community editing and deletion are not currently supported.

### Contribution Service

- The leaderboard shows user IDs; retrieve names from Identity Service.
- Role changes in the token take effect at the user's next login.
- Fake accounts can still earn points from each other within configured daily limits.
- There is no daily limit for volunteering approvals.
- Volunteering opportunities cannot currently be edited.

---

## Security notes

- Do not commit `.env` files, passwords, access tokens, private keys, generated Secret manifests or personal test credentials.
- Keep the generated `jwt-keys/` directory local. The repository `.gitignore` excludes `jwt-keys/` and `*.pem`.
- Create Kubernetes Secrets in each developer's own cluster. Do not share a real database password or private key through Git.
- Use a unique strong password for each environment. The current Kubernetes manifests reuse the `db-password` Secret key for PostgreSQL and RabbitMQ to simplify the demo; production deployments should use separate credentials and appropriately scoped Secrets.
- The example registration credentials in this README are placeholders. Use your own test accounts and passwords.
- The default CORS origins are intended for local frontend development. Change `CORS_ALLOWED_ORIGINS` for your actual frontend deployment.
- The Minikube manifests are for local development and demonstration, not a hardened production deployment.

---

## Project status and contribution workflow

The repository is a collaborative project. Before pushing changes:

1. Pull the latest team changes.
2. Create a feature branch for your work.
3. Test the affected service(s).
4. Build and verify the relevant Docker image(s) if you changed containerized code.
5. Update Kubernetes manifests and this README if deployment behavior or configuration changed.
6. Never commit local secrets, JWT private keys, generated credentials or local build output.
7. Open a Pull Request so the team can review the changes before merging.

For deployment issues, include the relevant command output, pod status and service logs when reporting the problem. Remove credentials and tokens before sharing logs.

---

## License

Add the project's chosen license here if/when one is selected.