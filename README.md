# <span style="color:hsl(217,80%,58%)">learning-k8s</span>

A real Kubernetes cluster on your own machine, started by one Docker Compose command, with two small Spring Boot services
in it. Both read their own tables in PostgreSQL, and each can call the other. Around them is what a cluster needs in
practice: Helm charts, an NGINX ingress, a dashboard, monitoring with Prometheus and Grafana, autoscaling, network rules and backups. Eleven small labs show the rest.

<a id="table-of-contents"></a>
## <a name="h-00-table-of-contents"><img src="images/icons/heading/README/00-table-of-contents.svg" height="36" align="middle" alt="Table of contents"></a>

1. 🚀 [Start Kubernetes and the apps](#start)
2. 🗺️ [The whole picture](#the-whole-picture)
3. 🔌 [The two services](#the-two-services)
4. 📦 [What happens during a deployment](#what-happens-during-a-deployment)
5. 🌐 [The way of a request](#the-way-of-a-request)
6. ⎈ [The Helm charts](#the-helm-charts)
7. 🔐 [ConfigMap and Secret](#configmap-and-secret)
8. 🖥️ [The dashboard and kubectl](#the-dashboard-and-kubectl)
9. 🧪 [Labs](#labs)
10. 📚 [Which concept is where](#which-concept-is-where)
11. 💻 [Change the code](#change-the-code)
12. 🩺 [When something doesn't work](#when-something-doesnt-work)

<a id="start"></a>

## <span style="color:hsl(151,80%,58%)">1. 🚀 <a name="h-01-start-kubernetes-and-the-apps"><img src="images/icons/heading/README/01-start-kubernetes-and-the-apps.svg" height="36" align="middle" alt="Start Kubernetes and the apps"></a></span>

### <span style="color:hsl(20,80%,58%)">Step 1: What you need</span>

- Docker with Compose, and about 4 GB of free memory for it
- `kubectl`, if you want to look into the cluster from your terminal
- the ports 6443, 5001, 8088, 8089 and 8443 free

Java and Maven are not necessary: the services are built inside Docker.

### <span style="color:hsl(80,80%,50%)">Step 2: Start everything</span>

```bash
git clone https://github.com/himnay/learning-k8s.git
cd learning-k8s
docker compose up -d --build
```

The first time this takes two to three minutes, and longer when the images still have to be downloaded. The command comes back when
everything runs. In this order it

1. builds the images of `catalog-service` and `order-service`,
2. starts Kubernetes: the control plane, then the two workers,
3. pushes the images to the local registry,
4. installs the ingress controller, the dashboard, the log collector, Prometheus and Grafana,
5. deploys PostgreSQL and the two services with Helm, and waits until they are ready,
6. opens the entrance, the load balancer on port 8088.

### <span style="color:hsl(300,70%,60%)">Step 3: Is Kubernetes running?</span>

```bash
export KUBECONFIG=$PWD/cluster/kubeconfig/kubeconfig.yaml      # fish: set -x KUBECONFIG $PWD/cluster/kubeconfig/kubeconfig.yaml
kubectl get nodes                                              # three nodes, all Ready
kubectl get pods -n shop                                       # catalog-service, order-service, postgres-0: READY 1/1
```

The variable counts for this terminal only. Your other clusters stay as they are.

### <span style="color:hsl(165,80%,45%)">Step 4: Open the apps</span>

```bash
curl "http://shop.localhost:8088/api/products?expand=orders"
curl "http://shop.localhost:8088/api/orders?expand=products"
```

All addresses are in the list [below](#addresses).

Names that end in `.localhost` always lead to your own machine, so there is nothing to add to the hosts file.

### <span style="color:hsl(45,80%,50%)">Step 5: Log in to the dashboard</span>

```bash
docker compose logs deployer                                   # the token is near the end
```

Open http://dashboard.localhost:8088 and paste the token.

The numbers of the cluster and of the two services are in [Grafana](#grafana): http://grafana.localhost:8088, `admin` / `admin`.

<a id="addresses"></a>

### <span style="color:hsl(210,80%,58%)">Important addresses</span>

<img src="images/tables/README/important-addresses.webp" width="671" alt="Table: Important addresses (Dashboard (Headlamp), Swagger UI of catalog-service, Swagger UI of order-service, Products, Products, with their orders, Orders, Orders, with their products, OpenAPI description (JSON), …)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: Important addresses -->
| What | Address | Login |
|---|---|---|
| Dashboard (Headlamp) | http://dashboard.localhost:8088 | token from `docker compose logs deployer` |
| Grafana | http://grafana.localhost:8088 | `admin` / `admin` |
| Swagger UI of catalog-service | http://shop.localhost:8088/api/products/swagger-ui.html | none |
| Swagger UI of order-service | http://shop.localhost:8088/api/orders/swagger-ui.html | none |
| Products | http://shop.localhost:8088/api/products | none |
| Products, with their orders | http://shop.localhost:8088/api/products?expand=orders | none |
| Orders | http://shop.localhost:8088/api/orders | none |
| Orders, with their products | http://shop.localhost:8088/api/orders?expand=products | none |
| OpenAPI description (JSON) | http://shop.localhost:8088/api/products/v3/api-docs and http://shop.localhost:8088/api/orders/v3/api-docs | none |
| The two services with https | https://shop.localhost:8443 plus the same path | own certificate, so the browser warns |
| Images in the registry | http://localhost:5001/v2/_catalog | none |
| Kubernetes API, for kubectl | https://localhost:6443 | `cluster/kubeconfig/kubeconfig.yaml` |
| PostgreSQL in the cluster | `localhost:15432`, database `postgres`, after `kubectl port-forward -n shop postgres-0 15432:5432` | `admin` / `admin` |
| Health of a service | http://localhost:9081/actuator/health, after `kubectl port-forward -n shop deploy/catalog-service 9081:8081` | none |
| Prometheus | http://localhost:9090, after `kubectl port-forward -n monitoring svc/prometheus 9090` | none |
| Canary of lab 10 | http://color.localhost:8089 | none |

</details>

### <span style="color:hsl(260,60%,65%)">Start, stop and restart later</span>

<img src="images/tables/README/start-stop-and-restart.webp" width="700" alt="Table: Start, stop and restart (start Kubernetes and the apps, start Kubernetes only, without the apps, deploy the apps after a code change, restart one app, stop one app, start it again, pause everything, to get the …)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: Start, stop and restart -->
| You want | Command |
|---|---|
| start Kubernetes and the apps | `docker compose up -d` |
| start Kubernetes only, without the apps | `docker compose up -d k3s-server k3s-agent-1 k3s-agent-2` |
| deploy the apps after a code change | `docker compose up -d --build` |
| restart one app | `kubectl rollout restart deployment/order-service -n shop` |
| stop one app | `kubectl scale deployment/order-service -n shop --replicas=0` |
| start it again | `kubectl scale deployment/order-service -n shop --replicas=1` |
| pause everything, to get the memory back | `docker compose stop`, later `docker compose up -d` |
| stop everything, keep the data | `docker compose down` |
| delete the cluster with all its data | `docker compose down -v` |

</details>

<a id="the-whole-picture"></a>

## <span style="color:hsl(288,80%,58%)">2. 🗺️ <a name="h-02-the-whole-picture"><img src="images/icons/heading/README/02-the-whole-picture.svg" height="36" align="middle" alt="The whole picture"></a></span>

Every node of the cluster is a container. The numbers show the order: 1 to 8 is a deployment, 9 to 13 is a request.

<img src="images/diagrams/readme-cluster.webp" width="1000" alt="The cluster: control plane, two worker nodes, add-ons, registry, NGINX load balancer, NGINX Ingress Controller and NGINX Gateway Fabric, with the steps of a deployment and of a request">

[k3s](https://k3s.io) is a complete, certified Kubernetes in one program. It differs from a big cluster in two places: the control plane is
a single process, and the state is in SQLite instead of etcd. For everything you do with it, that makes no difference.

<img src="images/tables/README/the-containers-in-docker-compose-yml.webp" width="700" alt="Table: The containers in docker-compose.yml (k3s-server, k3s-agent-1, k3s-agent-2, load-balancer, registry, catalog-image, order-image, image-push, deployer)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: The containers in docker-compose.yml -->
| Container | Job |
|---|---|
| `k3s-server` | the control plane. A taint keeps applications away from it |
| `k3s-agent-1`, `k3s-agent-2` | the workers. Their labels say they stand in different zones, one with an ssd and one with an hdd |
| `load-balancer` | nginx; plays the load balancer of a cloud: passes connections to a worker that is alive |
| `registry` | holds the two images; the nodes fetch them from here |
| `catalog-image`, `order-image`, `image-push` | build the images and push them, then end |
| `deployer` | runs [cluster/deploy.sh](cluster/deploy.sh) with `kubectl` and `helm`, then ends |

</details>

<a id="the-two-services"></a>

## <span style="color:hsl(256,80%,58%)">3. 🔌 <a name="h-03-the-two-services"><img src="images/icons/heading/README/03-the-two-services.svg" height="36" align="middle" alt="The two services"></a></span>

One endpoint each. Both have their own schema in the same PostgreSQL and never read the tables of the other one: they ask.

<img src="images/tables/README/the-two-services.webp" width="700" alt="Table: The two services (Endpoint, Calls the other one with, Schema in PostgreSQL, Port on your machine, without a cluster)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: The two services -->
| | catalog-service | order-service |
|---|---|---|
| Endpoint | `GET /api/products` | `GET /api/orders` |
| Calls the other one with | `?expand=orders` | `?expand=products` |
| Schema in PostgreSQL | `k8s_catalog` | `k8s_order` |
| Port on your machine, without a cluster | 8081 | 8082 |

</details>

The answer says which pod gave it, and which pod of the other service it called:

```json
{
  "servedBy":       { "pod": "catalog-service-769c98f9f9-n6qfn", "node": "k3s-agent-1", "environment": "dev" },
  "calledInstance": { "pod": "order-service-7b5759d697-sd9lg",   "node": "k3s-agent-2", "environment": "dev" },
  "products": [ { "id": 1, "name": "Keyboard", "price": 79.90, "orders": [ { "id": 1, "quantity": 2 } ] } ]
}
```

- ***No endless loop***: the inner call never contains `expand`.
- ***One service down doesn't take the other one down***: after two seconds at most, the caller answers without the missing part and adds a `warning`.
  Try it: `kubectl scale deployment order-service -n shop --replicas=0`. (With 0 the autoscaler pauses. Set it back to 1 afterwards.)

<a id="what-happens-during-a-deployment"></a>

## <span style="color:hsl(33,80%,58%)">4. 📦 <a name="h-04-what-happens-during-a-deployment"><img src="images/icons/heading/README/04-what-happens-during-a-deployment.svg" height="36" align="middle" alt="What happens during a deployment"></a></span>

<img src="images/diagrams/readme-deploy.webp" width="940" alt="Sequence: helm upgrade, API server, controllers, scheduler, kubelet, containerd, and the new pod until it is ready">

The old pod works until the new one is ready (`maxUnavailable: 0`), and then has time to finish its requests. In a test with
constant traffic, a rollout of both services lost none of 275 requests.

<a id="the-way-of-a-request"></a>

## <span style="color:hsl(196,80%,58%)">5. 🌐 <a name="h-05-the-way-of-a-request"><img src="images/icons/heading/README/05-the-way-of-a-request.svg" height="36" align="middle" alt="The way of a request"></a></span>

<img src="images/diagrams/readme-request.webp" width="940" alt="Sequence: browser, NGINX load balancer, NGINX Ingress Controller, catalog-service, CoreDNS, order-service and PostgreSQL">

<a id="the-helm-charts"></a>

## <span style="color:hsl(120,80%,58%)">6. ⎈ <a name="h-06-the-helm-charts"><img src="images/icons/heading/README/06-the-helm-charts.svg" height="36" align="middle" alt="The Helm charts"></a></span>

A chart is a set of templates, and `values.yaml` fills in the blanks. Both services need the same things, so there is one chart for a
service, and the shop uses it twice under two names (`alias` in [Chart.yaml](helm/shop/Chart.yaml)).

```text
helm/shop
├── values.yaml                 what is the same everywhere
├── values-dev.yaml             dev:  1 pod, up to 2 under load
├── values-prod.yaml            prod: always 2 pods
├── templates/                  PostgreSQL, Secret, Ingress, limits, network rules, backup
└── charts/microservice/        one Spring Boot service: Deployment, Service, ConfigMap,
                                autoscaler, disruption budget, service account, network rules
```

```bash
SHOP_ENVIRONMENT=prod docker compose up -d deployer       # the same images with other settings
```

The commands below need [helm](https://helm.sh) on your machine:

```bash
export KUBECONFIG=$PWD/cluster/kubeconfig/kubeconfig.yaml
helm template shop helm/shop -f helm/shop/values-dev.yaml  # only show the finished YAML
helm history shop -n shop                                 # every deployment is a revision
helm rollback shop 1 -n shop                              # back to an old one
helm test shop -n shop                                    # do the services reach each other?
```

<a id="configmap-and-secret"></a>

## <span style="color:hsl(325,80%,58%)">7. 🔐 <a name="h-07-configmap-and-secret"><img src="images/icons/heading/README/07-configmap-and-secret.svg" height="36" align="middle" alt="ConfigMap and Secret"></a></span>

<img src="images/tables/README/configmap-and-secret.webp" width="700" alt="Table: ConfigMap and Secret (Content, How the pod gets it, Who may read it in the dashboard, On the disk of the cluster)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: ConfigMap and Secret -->
| | ConfigMap `catalog-service` | Secret `postgres` |
|---|---|---|
| Content | ports, address of the other service, environment, JVM options | user and password of the database |
| How the pod gets it | all keys as environment variables (`envFrom`) | the user as a variable, the password as a file in `/etc/shop-secrets` |
| Who may read it in the dashboard | everybody who may see the namespace | only who may edit the namespace |
| On the disk of the cluster | plain | encrypted (`--secrets-encryption`) |

</details>

```bash
kubectl get configmap catalog-service -n shop -o yaml
kubectl get secret postgres -n shop -o jsonpath='{.data.POSTGRES_PASSWORD}' | base64 -d     # base64 is no protection
```

Pods read their variables only when they start. That is why the Deployment carries a checksum of the ConfigMap: a changed setting
changes the checksum, and Kubernetes starts new pods.

> The password `admin` is in this repository, because it is a demo on your own machine. For anything else, set
> `database.existingSecret` and let a tool such as the External Secrets Operator create the Secret from a vault.

<a id="the-dashboard-and-kubectl"></a>

## <span style="color:hsl(45,80%,58%)">8. 🖥️ <a name="h-08-the-dashboard-and-kubectl"><img src="images/icons/heading/README/08-the-dashboard-and-kubectl.svg" height="36" align="middle" alt="The dashboard and kubectl"></a></span>

Open http://dashboard.localhost:8088 and paste the token from `docker compose logs deployer`. It is valid for 24 hours; for a new one:

```bash
export KUBECONFIG=$PWD/cluster/kubeconfig/kubeconfig.yaml
kubectl create token dashboard-user -n headlamp --duration=24h
```

The token may look at everything, but change things only in `shop` and `lab` ([10-dashboard-user.yaml](cluster/platform/10-dashboard-user.yaml)).
The dashboard is Headlamp, because the old Kubernetes Dashboard was archived in January 2026. For the same reason the ingress controller is the one
from F5 NGINX: the community's `ingress-nginx` was retired in March 2026.

```bash
kubectl get pods -n shop -o wide                                    # which pod is on which node?
kubectl logs -n shop deploy/catalog-service -f
kubectl get hpa -n shop -w                                          # the autoscaler at work
kubectl create job -n shop --from=cronjob/postgres-backup backup-now
kubectl logs -n logging -l app=log-collector --prefix               # logs that outlive their pod
kubectl port-forward -n shop postgres-0 15432:5432                  # the database for your IDE: localhost:15432, admin / admin
```

`cluster/kubeconfig/kubeconfig.yaml` gives full control over this cluster. It is not in Git.

<a id="grafana"></a>

### <span style="color:hsl(20,80%,58%)">Grafana: the numbers</span>

Open http://grafana.localhost:8088 and log in with `admin` / `admin`. Grafana then asks for a new password: choose ***Skip***.
On every dashboard, the menu ***Switch dashboard*** at the top leads to the other ones and keeps the time range.

<img src="images/grafana-all-in-one.webp" width="1000" alt="The dashboard Kubernetes / All in one: CPU, memory, pods, objects and nodes of the cluster">

<img src="images/tables/README/the-dashboards.webp" width="700" alt="Table: The dashboards (Kubernetes / All in one, Kubernetes / Views / Global, K8S Dashboard, Kubernetes Dashboard, Spring Boot / catalog-service and order-service)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: The dashboards -->
| Dashboard | What it shows | From |
|---|---|---|
| Kubernetes / All in one | the start page: every widget of the next three, once. Filter by node, namespace and pod | made for this project |
| Kubernetes / Views / Global | the whole cluster | [15757](https://grafana.com/grafana/dashboards/15757-kubernetes-views-global/) |
| K8S Dashboard | nodes, pods and containers in big tables | [15661](https://grafana.com/grafana/dashboards/15661-k8s-dashboard-en-20250125/) |
| Kubernetes Dashboard | the cluster, disk and CoreDNS | [18283](https://grafana.com/grafana/dashboards/18283-kubernetes-dashboard/) |
| Spring Boot / catalog-service and order-service | requests, calls to the other service, JVM, database connections | [learning-observability](https://github.com/himnay/learning-observability) |

</details>

The numbers reach Prometheus in two ways:

- ***Kubernetes: Prometheus asks.*** Every 15 seconds it reads the kubelets (containers), kube-state-metrics (objects such as pods and
  Deployments), the node exporter (the machine) and CoreDNS. The five jobs are in [values-prometheus.yaml](cluster/values-prometheus.yaml).
- ***The two services: they send.*** `spring-boot-starter-opentelemetry` sends their metrics with OpenTelemetry (OTLP) straight to Prometheus. So
  Prometheus doesn't have to know which pods exist. The label `job` is the service and `instance` is the pod.

A dashboard is a file in [cluster/dashboards](cluster/dashboards). Changes in the browser are not saved: export the dashboard as JSON, replace the
file and run `docker compose up -d`. A few queries of the three dashboards from grafana.com are changed, because the names of some
metrics are newer here. In 18283, two memory widgets and the time zone are corrected.

> Every node reports the CPU and memory of the whole machine, because all three are containers on it. So the capacity of the cluster counts three
> times, and the percentages of the cluster are too low by the same factor. What pods and nodes *use* is correct.

<img src="images/grafana-spring-boot.webp" width="1000" alt="The dashboard of the two Spring Boot services: uptime, heap, CPU, threads and garbage collection of order-service">

<a id="labs"></a>

## <span style="color:hsl(227,80%,58%)">9. 🧪 <a name="h-09-labs"><img src="images/icons/heading/README/09-labs.svg" height="36" align="middle" alt="Labs"></a></span>

Each file explains itself in its first lines: what to run, and what to look for. All of them live in the namespace `lab`, so nothing can break the shop.

<img src="images/tables/README/labs.webp" width="860" alt="Table: Labs (01-pod-states, 02-probes, 03-qos, 04-scheduling, 05-sidecar, 06-load, 07-network-and-names, 08-service-account, 09-blue-green, 10-gateway-canary, 11-node-failure)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: Labs -->
| Lab | What you see |
|---|---|
| [01-pod-states](labs/01-pod-states.yaml) | `ImagePullBackOff`, `CrashLoopBackOff`, `OOMKilled`, `Pending` and `Completed`, on purpose |
| [02-probes](labs/02-probes.yaml) | a failed liveness probe restarts the container, a failed readiness probe only takes away the traffic |
| [03-qos](labs/03-qos.yaml) | Guaranteed, Burstable and BestEffort |
| [04-scheduling](labs/04-scheduling.yaml) | nodeSelector, affinity, anti-affinity, taint and toleration |
| [05-sidecar](labs/05-sidecar.yaml) | init container, sidecar and app in one pod |
| [06-load](labs/06-load.yaml) | a Job makes load, and the autoscaler adds a second pod |
| [07-network-and-names](labs/07-network-and-names.yaml) | the name is found, but the NetworkPolicy refuses the connection; ExternalName |
| [08-service-account](labs/08-service-account.yaml) | a pod calls the Kubernetes API with its token: 200 for pods, 403 for Secrets |
| [09-blue-green](labs/09-blue-green.yaml) | switch from blue to green by changing the selector of the Service |
| [10-gateway-canary](labs/10-gateway-canary.yaml) | Gateway API: 90 % of the requests to blue, 10 % to green |
| [11-node-failure](labs/11-node-failure.sh) | a node loses power: how long until its pods run elsewhere? |

</details>

<a id="which-concept-is-where"></a>

## <span style="color:hsl(90,80%,58%)">10. 📚 <a name="h-10-which-concept-is-where"><img src="images/icons/heading/README/10-which-concept-is-where.svg" height="36" align="middle" alt="Which concept is where"></a></span>

The order follows my notes about the core of Kubernetes.

<img src="images/tables/README/which-concept-is-where.webp" width="714" alt="Table: Which concept is where (Architecture, nodes, container runtime, Pod, init container, sidecar, Deployment, ReplicaSet, rolling update, rollback, Blue-green, canary, StatefulSet, volumes, CronJob, Job, …)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: Which concept is where -->
| Concept | Where to find it |
|---|---|
| Architecture, nodes, container runtime | [docker-compose.yml](docker-compose.yml); `docker compose exec k3s-agent-1 crictl ps` |
| Pod, init container, sidecar | [deployment.yaml](helm/shop/charts/microservice/templates/deployment.yaml), labs 1 and 5 |
| Deployment, ReplicaSet, rolling update, rollback | [deployment.yaml](helm/shop/charts/microservice/templates/deployment.yaml), `helm rollback` |
| Blue-green, canary | labs 9 and 10 |
| StatefulSet, volumes, CronJob, Job | [postgres.yaml](helm/shop/templates/postgres.yaml), lab 6 |
| DaemonSet, logs | [30-log-collector.yaml](cluster/platform/30-log-collector.yaml) |
| Startup, liveness and readiness probe, restart policy | [deployment.yaml](helm/shop/charts/microservice/templates/deployment.yaml), labs 1 and 2 |
| Requests, limits, QoS, quota, LimitRange | [limits.yaml](helm/shop/templates/limits.yaml), lab 3 |
| Autoscaler (1 to 2 pods), disruption budget | [autoscaling.yaml](helm/shop/charts/microservice/templates/autoscaling.yaml), lab 6 |
| Spreading, affinity, taints | [deployment.yaml](helm/shop/charts/microservice/templates/deployment.yaml), lab 4 |
| Labels, selectors, Service types, DNS | [service.yaml](helm/shop/charts/microservice/templates/service.yaml), labs 7 and 9 |
| Ingress, host and path, TLS, reverse proxy | [ingress.yaml](helm/shop/templates/ingress.yaml) |
| Load balancer of the cloud | [load-balancer.conf](cluster/load-balancer.conf) |
| Gateway API | lab 10 |
| ConfigMap, Secret, Downward API | [configmap.yaml](helm/shop/charts/microservice/templates/configmap.yaml), [secret.yaml](helm/shop/templates/secret.yaml) |
| Service account, token, RBAC | [10-dashboard-user.yaml](cluster/platform/10-dashboard-user.yaml), lab 8 |
| Namespace, NetworkPolicy, Pod Security | [network.yaml](helm/shop/templates/network.yaml), [00-namespaces.yaml](cluster/platform/00-namespaces.yaml), lab 7 |
| Admission policy | [20-image-policy.yaml](cluster/platform/20-image-policy.yaml): refuses images without a fixed version |
| Monitoring, metrics, OpenTelemetry | [values-prometheus.yaml](cluster/values-prometheus.yaml), [values-grafana.yaml](cluster/values-grafana.yaml), [Grafana](#grafana) |
| Audit log | [audit-policy.yaml](cluster/audit-policy.yaml) |
| CI/CD | [ci.yml](.github/workflows/ci.yml): tests, then the whole cluster |

</details>

***Not here***: EKS, kOps and the load balancers of AWS need an AWS account. Istio, the VPA and node autoscaling are left out, because the cluster
should fit on a laptop.

<a id="change-the-code"></a>

## <span style="color:hsl(272,80%,58%)">11. 💻 <a name="h-11-change-the-code"><img src="images/icons/heading/README/11-change-the-code.svg" height="36" align="middle" alt="Change the code"></a></span>

```bash
./mvnw verify                                          # tests, with a PostgreSQL in Docker
docker compose up -d --build                           # new images, then a rolling update
```

The parent POMs, `learning-bom` and `super-pom`, are not on Maven Central. For `./mvnw` on your machine, install both once from
their repositories. The Docker build fetches them by itself.

Without a cluster, both services also run on your machine. They use the PostgreSQL installed on it (`localhost:5432`, database `postgres`, `admin` / `admin`):

```bash
./mvnw -pl catalog-service spring-boot:run             # http://localhost:8081/api/products
./mvnw -pl order-service spring-boot:run               # http://localhost:8082/api/orders
```

<a id="when-something-doesnt-work"></a>

## <span style="color:hsl(10,80%,58%)">12. 🩺 <a name="h-12-when-something-doesn-t-work"><img src="images/icons/heading/README/12-when-something-doesn-t-work.svg" height="36" align="middle" alt="When something doesn&#x27;t work"></a></span>

Look from the inside out: first the pod, then the Service, then the Ingress.

```bash
export KUBECONFIG=$PWD/cluster/kubeconfig/kubeconfig.yaml
kubectl get pods -n shop                                              # Running and READY 1/1?
kubectl describe pod <name> -n shop                                   # the events at the end say why not
kubectl logs <name> -n shop --previous                                # the last words before a restart
kubectl get endpointslices -n shop                                    # does the Service have pods?
kubectl logs -n nginx-ingress deploy/nginx-ingress-controller         # does the Ingress know the rule?
```

<img src="images/tables/README/common-problems.webp" width="700" alt="Table: Common problems (docker compose up waits at the deployer, nodes change to NotReady, everything is slow, port is already allocated, too many open files in the log of a node, the services answer 502 for a moment …)">

<details><summary>Table as text (to search, copy and use the links)</summary>

<!-- title: Common problems -->
| You see | Reason | What to do |
|---|---|---|
| `docker compose up` waits at the deployer | something doesn't get ready; after six minutes Helm gives up | `docker compose logs deployer`, then the commands above |
| nodes change to `NotReady`, everything is slow, Grafana doesn't load | Docker has too little memory | stop other containers, or give Docker Desktop more memory |
| `port is already allocated` | another program uses 6443, 5001, 8088, 8089 or 8443 | change the left number in `docker-compose.yml` |
| `too many open files` in the log of a node | several clusters run on one Linux kernel | `sudo sysctl fs.inotify.max_user_instances=512` |

</details>
