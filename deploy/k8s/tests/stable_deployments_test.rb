# frozen_string_literal: true

require "minitest/autorun"
require "yaml"

class StableDeploymentsTest < Minitest::Test
  ROOT = File.expand_path("../../..", __dir__)

  CASES = {
    "tms-browser" => {
      file: "deploy/k8s/deployments/tms-browser-deployment.yaml",
      container: "browser",
      image: "swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-browser:real-browser-mvp",
      strategy: "Recreate"
    },
    "tms-demo-api" => {
      file: "deploy/k8s/deployments/tms-demo-api-deployment.yaml",
      container: "api",
      image: "swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-demo-backend:auto-collection-mvp",
      strategy: "Recreate"
    },
    "tms-demo-web" => {
      file: "deploy/k8s/deployments/tms-demo-web-deployment.yaml",
      container: "web",
      image: "swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-demo-frontend:auto-collection-mvp",
      strategy: "RollingUpdate"
    }
  }.freeze

  CASES.each do |deployment_name, contract|
    define_method("test_#{deployment_name.tr('-', '_')}_满足稳定标签发布契约") do
      path = File.join(ROOT, contract.fetch(:file))
      assert File.exist?(path), "缺少运维交付文件：#{contract.fetch(:file)}"

      manifest = YAML.safe_load(File.read(path))
      assert_equal "apps/v1", manifest.fetch("apiVersion")
      assert_equal "Deployment", manifest.fetch("kind")
      assert_equal deployment_name, manifest.dig("metadata", "name")
      assert_equal "tms-demo", manifest.dig("metadata", "namespace")
      assert_equal contract.fetch(:strategy), manifest.dig("spec", "strategy", "type")

      pod_spec = manifest.dig("spec", "template", "spec")
      assert_equal [{ "name" => "swr-pull" }], pod_spec.fetch("imagePullSecrets")
      assert_equal "Always", pod_spec.fetch("restartPolicy")

      containers = pod_spec.fetch("containers")
      assert_equal 1, containers.length
      container = containers.first
      assert_equal contract.fetch(:container), container.fetch("name")
      assert_equal contract.fetch(:image), container.fetch("image")
      assert_equal "Always", container.fetch("imagePullPolicy")

      labels = manifest.dig("spec", "selector", "matchLabels")
      assert_equal labels, manifest.dig("spec", "template", "metadata", "labels")
      assert_equal deployment_name, labels.fetch("app")
    end
  end

  def test_browser保留共享profile和运行时端口
    manifest = load_manifest("tms-browser")
    container = only_container(manifest)

    assert_equal %w[cdp clipboard novnc], container.fetch("ports").map { |port| port.fetch("name") }.sort
    assert_equal ["profile", "tmp"], container.fetch("volumeMounts").map { |mount| mount.fetch("name") }
    assert_equal "browser-profile", manifest.dig("spec", "template", "spec", "volumes", 0,
                                                 "persistentVolumeClaim", "claimName")
    refute_nil container["readinessProbe"]
  end

  def test_browser无pvc版使用pod临时profile并保留启动契约
    path = File.join(ROOT, "deploy/k8s/deployments/tms-browser-deployment-no-pvc.yaml")
    assert File.exist?(path), "缺少无 PVC 浏览器运维交付文件"

    manifest = YAML.safe_load(File.read(path))
    assert_equal "apps/v1", manifest.fetch("apiVersion")
    assert_equal "Deployment", manifest.fetch("kind")
    assert_equal "tms-browser", manifest.dig("metadata", "name")
    assert_equal "tms-demo", manifest.dig("metadata", "namespace")
    assert_equal "Recreate", manifest.dig("spec", "strategy", "type")

    pod_spec = manifest.dig("spec", "template", "spec")
    volumes = pod_spec.fetch("volumes").to_h { |volume| [volume.fetch("name"), volume] }
    assert_equal "2Gi", volumes.dig("profile", "emptyDir", "sizeLimit")
    assert_equal "1Gi", volumes.dig("tmp", "emptyDir", "sizeLimit")
    volumes.each_value do |volume|
      refute volume.key?("persistentVolumeClaim"), "无 PVC 版不能引用 persistentVolumeClaim"
    end

    container = pod_spec.fetch("containers").fetch(0)
    assert_equal "swr.cn-north-9.myhuaweicloud.com/wlyd-test/tms-browser:real-browser-mvp",
                 container.fetch("image")
    assert_equal "Always", container.fetch("imagePullPolicy")
    assert_equal %w[profile tmp], container.fetch("volumeMounts").map { |mount| mount.fetch("name") }
    assert_equal %w[cdp clipboard novnc], container.fetch("ports").map { |port| port.fetch("name") }.sort
    assert_equal true, container.dig("securityContext", "readOnlyRootFilesystem")
    assert_equal false, container.dig("securityContext", "allowPrivilegeEscalation")
    refute_nil container["readinessProbe"]
  end

  def test_api保留数据库密钥和共享浏览器连接
    manifest = load_manifest("tms-demo-api")
    container = only_container(manifest)
    env = container.fetch("env").to_h { |item| [item.fetch("name"), item] }

    assert_equal "tms-demo-secrets", env.dig("DB_PASSWORD", "valueFrom", "secretKeyRef", "name")
    assert_equal "shared", env.dig("BROWSER_RUNTIME", "value")
    assert_equal "http://tms-browser:9222", env.dig("TMS_DEMO_BROWSER_SHARED_CDP_URL", "value")
    refute_nil container["readinessProbe"]
    refute_nil container["livenessProbe"]
  end

  def test_web滚动更新期间至少保留一个可用实例
    manifest = load_manifest("tms-demo-web")

    assert_equal 0, manifest.dig("spec", "strategy", "rollingUpdate", "maxUnavailable")
    assert_equal 1, manifest.dig("spec", "strategy", "rollingUpdate", "maxSurge")
    refute_nil only_container(manifest)["readinessProbe"]
  end

  private

  def load_manifest(deployment_name)
    contract = CASES.fetch(deployment_name)
    path = File.join(ROOT, contract.fetch(:file))
    assert File.exist?(path), "缺少运维交付文件：#{contract.fetch(:file)}"
    YAML.safe_load(File.read(path))
  end

  def only_container(manifest)
    manifest.dig("spec", "template", "spec", "containers").fetch(0)
  end
end
