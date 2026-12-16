terraform {
  required_version = ">= 1.6.0"
  required_providers {
    kubernetes = {
      source  = "hashicorp/kubernetes"
      version = "~> 2.30"
    }
  }
}

variable "namespace" {
  type    = string
  default = "finops-prod"
}

resource "kubernetes_namespace" "finops" {
  metadata {
    name = var.namespace
    labels = {
      "app.kubernetes.io/part-of" = "finops-platform"
      "security.finops/isolated"  = "true"
    }
  }
}
