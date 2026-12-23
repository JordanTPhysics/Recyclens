#!/usr/bin/env bash
# One-time Google Cloud setup for the Recyclens vision API.
# A human runs this. It creates billable resources. Do not commit secrets.
#
# Usage:
#   export PROJECT_ID=your-gcp-project
#   export REGION=europe-west2
#   export GITHUB_REPOSITORY=owner/recyclens
#   export GEMINI_API_KEY=...   # Google AI Studio key; never echo it
#   bash infra/scripts/setup-vision-cloud-run.sh

set -euo pipefail

: "${PROJECT_ID:?Set PROJECT_ID}"
: "${REGION:?Set REGION}"
: "${GITHUB_REPOSITORY:?Set GITHUB_REPOSITORY as owner/name}"
: "${GEMINI_API_KEY:?Set GEMINI_API_KEY}"

ARTIFACT_REPOSITORY="${ARTIFACT_REPOSITORY:-recyclens}"
SERVICE="${SERVICE:-recyclens-vision-api}"
POOL_ID="${POOL_ID:-github}"
PROVIDER_ID="${PROVIDER_ID:-github}"
DEPLOY_SA_NAME="${DEPLOY_SA_NAME:-recyclens-vision-deploy}"
RUNTIME_SA_NAME="${RUNTIME_SA_NAME:-recyclens-vision-runtime}"

DEPLOY_SA="${DEPLOY_SA_NAME}@${PROJECT_ID}.iam.gserviceaccount.com"
RUNTIME_SA="${RUNTIME_SA_NAME}@${PROJECT_ID}.iam.gserviceaccount.com"

echo "Using project ${PROJECT_ID} in ${REGION}"
gcloud config set project "${PROJECT_ID}"

gcloud services enable \
  run.googleapis.com \
  artifactregistry.googleapis.com \
  secretmanager.googleapis.com \
  iam.googleapis.com \
  iamcredentials.googleapis.com

if ! gcloud artifacts repositories describe "${ARTIFACT_REPOSITORY}" --location="${REGION}" >/dev/null 2>&1; then
  gcloud artifacts repositories create "${ARTIFACT_REPOSITORY}" \
    --repository-format=docker \
    --location="${REGION}" \
    --description="Recyclens container images"
fi

if ! gcloud iam service-accounts describe "${DEPLOY_SA}" >/dev/null 2>&1; then
  gcloud iam service-accounts create "${DEPLOY_SA_NAME}" \
    --display-name="Recyclens vision API deployer"
fi

if ! gcloud iam service-accounts describe "${RUNTIME_SA}" >/dev/null 2>&1; then
  gcloud iam service-accounts create "${RUNTIME_SA_NAME}" \
    --display-name="Recyclens vision API runtime"
fi

if ! gcloud secrets describe GEMINI_API_KEY >/dev/null 2>&1; then
  printf '%s' "${GEMINI_API_KEY}" | gcloud secrets create GEMINI_API_KEY --data-file=-
else
  printf '%s' "${GEMINI_API_KEY}" | gcloud secrets versions add GEMINI_API_KEY --data-file=-
fi

gcloud secrets add-iam-policy-binding GEMINI_API_KEY \
  --member="serviceAccount:${RUNTIME_SA}" \
  --role="roles/secretmanager.secretAccessor" \
  --quiet

gcloud projects add-iam-policy-binding "${PROJECT_ID}" \
  --member="serviceAccount:${DEPLOY_SA}" \
  --role="roles/run.admin" \
  --quiet

gcloud projects add-iam-policy-binding "${PROJECT_ID}" \
  --member="serviceAccount:${DEPLOY_SA}" \
  --role="roles/artifactregistry.writer" \
  --quiet

gcloud iam service-accounts add-iam-policy-binding "${RUNTIME_SA}" \
  --member="serviceAccount:${DEPLOY_SA}" \
  --role="roles/iam.serviceAccountUser" \
  --quiet

if ! gcloud iam workload-identity-pools describe "${POOL_ID}" --location=global >/dev/null 2>&1; then
  gcloud iam workload-identity-pools create "${POOL_ID}" \
    --location=global \
    --display-name="GitHub Actions"
fi

REPO_ID=""
if command -v gh >/dev/null 2>&1; then
  REPO_ID="$(gh api "repos/${GITHUB_REPOSITORY}" --jq .id)"
fi

ATTRIBUTE_CONDITION="assertion.repository=='${GITHUB_REPOSITORY}'"
if [ -n "${REPO_ID}" ]; then
  ATTRIBUTE_CONDITION="assertion.repository_id=='${REPO_ID}'"
fi

if ! gcloud iam workload-identity-pools providers describe "${PROVIDER_ID}" \
  --location=global \
  --workload-identity-pool="${POOL_ID}" >/dev/null 2>&1; then
  gcloud iam workload-identity-pools providers create-oidc "${PROVIDER_ID}" \
    --location=global \
    --workload-identity-pool="${POOL_ID}" \
    --display-name="GitHub" \
    --issuer-uri="https://token.actions.githubusercontent.com/" \
    --attribute-mapping="google.subject=assertion.sub,attribute.repository=assertion.repository,attribute.repository_id=assertion.repository_id" \
    --attribute-condition="${ATTRIBUTE_CONDITION}"
fi

PROJECT_NUMBER="$(gcloud projects describe "${PROJECT_ID}" --format='value(projectNumber)')"
PROVIDER_RESOURCE="projects/${PROJECT_NUMBER}/locations/global/workloadIdentityPools/${POOL_ID}/providers/${PROVIDER_ID}"

if [ -n "${REPO_ID}" ]; then
  PRINCIPAL="principalSet://iam.googleapis.com/projects/${PROJECT_NUMBER}/locations/global/workloadIdentityPools/${POOL_ID}/attribute.repository_id/${REPO_ID}"
else
  PRINCIPAL="principalSet://iam.googleapis.com/projects/${PROJECT_NUMBER}/locations/global/workloadIdentityPools/${POOL_ID}/attribute.repository/${GITHUB_REPOSITORY}"
fi

gcloud iam service-accounts add-iam-policy-binding "${DEPLOY_SA}" \
  --role="roles/iam.workloadIdentityUser" \
  --member="${PRINCIPAL}" \
  --quiet

cat <<EOF

Setup finished. Add these GitHub repository variables:

  GCP_PROJECT_ID=${PROJECT_ID}
  GCP_REGION=${REGION}
  GCP_WORKLOAD_IDENTITY_PROVIDER=${PROVIDER_RESOURCE}
  GCP_SERVICE_ACCOUNT=${DEPLOY_SA}
  GCP_ARTIFACT_REPOSITORY=${ARTIFACT_REPOSITORY}
  CLOUD_RUN_SERVICE=${SERVICE}
  CLOUD_RUN_RUNTIME_SERVICE_ACCOUNT=${RUNTIME_SA}

Then push to main or run the deploy-vision-api workflow.
EOF
