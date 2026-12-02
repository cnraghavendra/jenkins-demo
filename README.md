# Jenkins Distributed Build Lab: 1 Controller + 2 Agents with Multipass

A hands-on Jenkins project for macOS using Multipass to create three
Ubuntu virtual machines:

-   **Jenkins controller (master):** hosts the Jenkins UI and
    coordinates builds.
-   **Agent 1:** runs checkout and unit-test stages.
-   **Agent 2:** runs packaging stages and archives build artifacts.

The lab uses Ubuntu 24.04, Java 21, Jenkins LTS, Git, and Maven.

> **Terminology:** Jenkins now generally uses *controller* rather than
> *master*. The older term may still appear in UI labels or existing
> documentation.

------------------------------------------------------------------------

## 1. Architecture

``` text
                         MacBook Pro (macOS)
                                  |
                              Multipass
                                  |
             +--------------------+--------------------+
             |                    |                    |
      jenkins-master        jenkins-agent1       jenkins-agent2
      Ubuntu 24.04           Ubuntu 24.04         Ubuntu 24.04
      Jenkins LTS             Java 21              Java 21
      Java 21                 Maven                Maven
      Port 8080               Git                  Git
             |                    ^                    ^
             +------ Jenkins inbound agents ----------+
                    over HTTP/WebSocket (8080)
```

The controller schedules work. Agent 1 and Agent 2 execute pipeline
steps on their own machines.

### Suggested VM resources

  VM                   CPU    RAM    Disk
  ------------------ ----- ------ -------
  `jenkins-master`       2   4 GB   20 GB
  `jenkins-agent1`       2   2 GB   15 GB
  `jenkins-agent2`       2   2 GB   15 GB

Make sure your Mac has enough available memory and disk space before
creating all three VMs.

------------------------------------------------------------------------

## 2. Prerequisites on macOS

Install Multipass if it is not already installed:

-   [Multipass for macOS](https://canonical.com/multipass/install)

Verify:

``` bash
multipass version
multipass list
```

------------------------------------------------------------------------

## 3. Create the three Ubuntu instances

Run these commands from the **Mac terminal**:

``` bash
multipass launch 24.04 \
  --name jenkins-master \
  --cpus 2 \
  --memory 4G \
  --disk 20G

multipass launch 24.04 \
  --name jenkins-agent1 \
  --cpus 2 \
  --memory 2G \
  --disk 15G

multipass launch 24.04 \
  --name jenkins-agent2 \
  --cpus 2 \
  --memory 2G \
  --disk 15G
```

Check the VMs and their IP addresses:

``` bash
multipass list
multipass info jenkins-master
multipass info jenkins-agent1
multipass info jenkins-agent2
```

Record the controller IP. In the remaining instructions, replace
`MASTER_IP` with this actual IP address. Do not assume the sample IPs
from tutorials; Multipass assigns addresses for your environment.

------------------------------------------------------------------------

## 4. Install Java, Git, and Maven

Run the following from the **Mac terminal**. This installs the build
prerequisites on all three VMs:

``` bash
multipass exec jenkins-master -- \
  bash -lc 'sudo apt update && sudo apt install -y openjdk-21-jdk git maven'

multipass exec jenkins-agent1 -- \
  bash -lc 'sudo apt update && sudo apt install -y openjdk-21-jdk git maven'

multipass exec jenkins-agent2 -- \
  bash -lc 'sudo apt update && sudo apt install -y openjdk-21-jdk git maven'
```

Verify:

``` bash
multipass exec jenkins-master -- java -version
multipass exec jenkins-agent1 -- java -version
multipass exec jenkins-agent2 -- java -version

multipass exec jenkins-agent1 -- mvn -version
multipass exec jenkins-agent2 -- mvn -version
```

------------------------------------------------------------------------

## 5. Install Jenkins LTS on the controller

Enter the controller:

``` bash
multipass shell jenkins-master
```

Run these commands **inside `jenkins-master`**:

``` bash
sudo apt update
sudo apt install -y fontconfig openjdk-21-jre wget
sudo mkdir -p /etc/apt/keyrings
```

Add the Jenkins repository signing key and LTS repository:

``` bash
sudo wget -O /etc/apt/keyrings/jenkins-keyring.asc \
  https://pkg.jenkins.io/debian-stable/jenkins.io-2026.key

echo "deb [signed-by=/etc/apt/keyrings/jenkins-keyring.asc] \
  https://pkg.jenkins.io/debian-stable binary/" \
  | sudo tee /etc/apt/sources.list.d/jenkins.list
```

Install and start Jenkins:

``` bash
sudo apt update
sudo apt install -y jenkins
sudo systemctl enable jenkins
sudo systemctl start jenkins
sudo systemctl status jenkins
```

Retrieve the initial administrator password:

``` bash
sudo cat /var/lib/jenkins/secrets/initialAdminPassword
```

Copy it securely. Exit the VM:

``` bash
exit
```

> If the repository key URL or package installation fails, consult the
> current [official Jenkins Linux installation
> instructions](https://www.jenkins.io/doc/book/installing/linux/).
> Repository key filenames can change over time.

------------------------------------------------------------------------

## 6. Open the Jenkins dashboard

Get the controller IP:

``` bash
multipass info jenkins-master
```

Open this URL in your Mac browser, replacing the example IP:

``` text
http://MASTER_IP:8080
```

Complete the setup wizard:

1.  Enter the initial administrator password.
2.  Install suggested plugins.
3.  Create an administrator account.
4.  Confirm the Jenkins URL.
5.  Open the Jenkins dashboard.

The controller must be reachable from both agent VMs on TCP port
**8080**.

------------------------------------------------------------------------

## 7. Prepare both agent VMs

We will use Jenkins inbound agents over **WebSocket**. This avoids
configuring SSH-based agent launch. The agents initiate the connection
to the controller over HTTP port 8080.

Create a `jenkins` user and agent directory on Agent 1:

``` bash
multipass exec jenkins-agent1 -- \
  sudo useradd -m -s /bin/bash jenkins

multipass exec jenkins-agent1 -- \
  sudo mkdir -p /home/jenkins/agent

multipass exec jenkins-agent1 -- \
  sudo chown -R jenkins:jenkins /home/jenkins
```

Repeat on Agent 2:

``` bash
multipass exec jenkins-agent2 -- \
  sudo useradd -m -s /bin/bash jenkins

multipass exec jenkins-agent2 -- \
  sudo mkdir -p /home/jenkins/agent

multipass exec jenkins-agent2 -- \
  sudo chown -R jenkins:jenkins /home/jenkins
```

### Test connectivity from both agents

Replace `MASTER_IP` with the actual controller IP:

``` bash
multipass exec jenkins-agent1 -- \
  curl -I http://MASTER_IP:8080/login

multipass exec jenkins-agent2 -- \
  curl -I http://MASTER_IP:8080/login
```

An HTTP response indicates that the controller web port is reachable. If
it fails, check the IP, VM state, controller service, and
network/firewall rules.

------------------------------------------------------------------------

## 8. Create the agent nodes in Jenkins

In the Jenkins UI:

1.  Open **Manage Jenkins → Nodes** (the exact menu wording may vary by
    Jenkins version).
2.  Select **New Node**.
3.  Create a permanent node named `agent1`.
4.  Configure the fields below.
5.  Save, then repeat for `agent2`.

### Agent configuration

  -----------------------------------------------------------------------
  Setting                 Agent 1                 Agent 2
  ----------------------- ----------------------- -----------------------
  Node name               `agent1`                `agent2`

  Type                    Permanent Agent         Permanent Agent

  Remote root directory   `/home/jenkins/agent`   `/home/jenkins/agent`

  Number of executors     `1`                     `1`

  Labels                  `agent1`                `agent2`

  Usage                   Only build jobs with    Only build jobs with
                          matching labels         matching labels

  Launch method           Launch agent by         Launch agent by
                          connecting it to the    connecting it to the
                          controller              controller
  -----------------------------------------------------------------------

Use the inbound-agent launch option shown by your Jenkins version. Each
node has its **own unique secret**. Never share or interchange these
secrets.

### Download `agent.jar` on Agent 1

``` bash
multipass exec jenkins-agent1 -- \
  sudo wget http://MASTER_IP:8080/jnlpJars/agent.jar \
  -O /home/jenkins/agent/agent.jar

multipass exec jenkins-agent1 -- \
  sudo chown jenkins:jenkins /home/jenkins/agent/agent.jar
```

### Download `agent.jar` on Agent 2

``` bash
multipass exec jenkins-agent2 -- \
  sudo wget http://MASTER_IP:8080/jnlpJars/agent.jar \
  -O /home/jenkins/agent/agent.jar

multipass exec jenkins-agent2 -- \
  sudo chown jenkins:jenkins /home/jenkins/agent/agent.jar
```

### Connect Agent 1

Open the `agent1` node page in Jenkins and copy its generated
inbound-agent command. It will resemble:

``` bash
java -jar agent.jar \
  -url http://MASTER_IP:8080/ \
  -secret AGENT1_SECRET \
  -name agent1 \
  -webSocket \
  -workDir /home/jenkins/agent
```

Run it from the Mac terminal, substituting the actual IP and the
**agent1 secret**:

``` bash
multipass exec jenkins-agent1 -- \
  sudo -u jenkins java -jar /home/jenkins/agent/agent.jar \
  -url http://MASTER_IP:8080/ \
  -secret AGENT1_SECRET \
  -name agent1 \
  -webSocket \
  -workDir /home/jenkins/agent
```

### Connect Agent 2

Copy the generated command from the `agent2` node page. Use the **agent2
secret**:

``` bash
multipass exec jenkins-agent2 -- \
  sudo -u jenkins java -jar /home/jenkins/agent/agent.jar \
  -url http://MASTER_IP:8080/ \
  -secret AGENT2_SECRET \
  -name agent2 \
  -webSocket \
  -workDir /home/jenkins/agent
```

Keep these agent processes running for the initial test. Do not commit
agent secrets to GitHub or paste them into shared logs.

### Verify the nodes

Open **Manage Jenkins → Nodes**. Confirm that `agent1` and `agent2` both
show **Online**.

------------------------------------------------------------------------

## 9. Create a first test job on Agent 1

In Jenkins:

1.  Select **New Item**.
2.  Name it `Agent1-Test-Job`.
3.  Select **Pipeline**, then click OK.
4.  In the Pipeline section, choose **Pipeline script**.
5.  Paste and save:

``` groovy
pipeline {
    agent {
        label 'agent1'
    }

    stages {
        stage('Check Agent') {
            steps {
                sh 'hostname'
                sh 'whoami'
                sh 'java -version'
                sh 'mvn -version'
            }
        }

        stage('Build Information') {
            steps {
                sh 'echo "Hello from Jenkins Agent 1"'
                sh 'date'
                sh 'pwd'
            }
        }
    }
}
```

Click **Build Now**, then open the build's **Console Output**. Confirm
that the hostname is the Agent 1 VM and the build finishes successfully.

## 10. Create a first test job on Agent 2

Create another Pipeline named `Agent2-Test-Job` and use:

``` groovy
pipeline {
    agent {
        label 'agent2'
    }

    stages {
        stage('Agent 2 Information') {
            steps {
                sh 'hostname'
                sh 'whoami'
                sh 'java -version'
                sh 'mvn -version'
            }
        }

        stage('Agent 2 Build') {
            steps {
                sh 'echo "Hello from Jenkins Agent 2"'
                sh 'date'
                sh 'pwd'
            }
        }
    }
}
```

Build it and confirm the Console Output shows Agent 2's hostname.

------------------------------------------------------------------------

## 11. Build a Java Maven demo project

Create the project on your **Mac**:

``` bash
mkdir -p ~/Desktop/jenkins-demo
cd ~/Desktop/jenkins-demo

mkdir -p src/main/java/com/demo
mkdir -p src/test/java/com/demo
```

### `pom.xml`

Create `pom.xml` in the project root:

``` xml
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">

    <modelVersion>4.0.0</modelVersion>

    <groupId>com.demo</groupId>
    <artifactId>jenkins-demo</artifactId>
    <version>1.0</version>

    <properties>
        <maven.compiler.source>21</maven.compiler.source>
        <maven.compiler.target>21</maven.compiler.target>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <junit.version>5.10.2</junit.version>
    </properties>

    <dependencies>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <version>${junit.version}</version>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.2.5</version>
            </plugin>
        </plugins>
    </build>
</project>
```

### `src/main/java/com/demo/App.java`

``` java
package com.demo;

public class App {
    public static String message() {
        return "Hello Jenkins Distributed Pipeline";
    }

    public static void main(String[] args) {
        System.out.println(message());
    }
}
```

### `src/test/java/com/demo/AppTest.java`

``` java
package com.demo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AppTest {
    @Test
    void testMessage() {
        assertEquals(
            "Hello Jenkins Distributed Pipeline",
            App.message()
        );
    }
}
```

### Test locally

From the project root:

``` bash
mvn clean test
```

Confirm that the test passes before pushing the project.

------------------------------------------------------------------------

## 12. Push the Maven project to GitHub

Create an empty repository on GitHub named `jenkins-demo`:

-   [Create a GitHub repository](https://github.com/new)

From the project root on your Mac:

``` bash
git init
git add .
git commit -m "Initial Jenkins Maven project"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/jenkins-demo.git
git push -u origin main
```

Replace `YOUR_USERNAME` with your GitHub username.

If `origin` already exists, update it instead of adding it again:

``` bash
git remote set-url origin https://github.com/YOUR_USERNAME/jenkins-demo.git
```

If Git reports `src refspec main does not match any`, check that at
least one commit exists:

``` bash
git status
git log --oneline
```

If there is no commit, stage and commit the files before pushing.

------------------------------------------------------------------------

## 13. Create the distributed Maven CI pipeline

Create a Pipeline job in Jenkins named `Jenkins-Distributed-CI-CD`.

Choose **Pipeline script** and paste the following. Replace
`YOUR_USERNAME` with your GitHub username.

``` groovy
pipeline {
    agent none

    options {
        timestamps()
    }

    stages {
        stage('Checkout and Test - Agent 1') {
            agent {
                label 'agent1'
            }

            steps {
                echo 'Running build on Agent 1'

                git branch: 'main',
                    url: 'https://github.com/YOUR_USERNAME/jenkins-demo.git'

                sh 'hostname'
                sh 'mvn clean test'
            }
        }

        stage('Build Package - Agent 2') {
            agent {
                label 'agent2'
            }

            steps {
                echo 'Running package on Agent 2'

                git branch: 'main',
                    url: 'https://github.com/YOUR_USERNAME/jenkins-demo.git'

                sh 'hostname'
                sh 'mvn clean package'

                archiveArtifacts artifacts: 'target/*.jar',
                    fingerprint: true
            }
        }
    }

    post {
        success {
            echo 'Jenkins pipeline completed successfully!'
        }

        failure {
            echo 'Jenkins pipeline failed. Check console output.'
        }

        always {
            echo 'Pipeline execution completed.'
        }
    }
}
```

Save and select **Build Now**.

### Expected execution

  Pipeline operation   Machine   What happens
  -------------------- --------- ----------------------------------------------
  Git checkout         Agent 1   Gets source code
  Unit tests           Agent 1   Runs `mvn clean test`
  Git checkout         Agent 2   Gets source code again
  Package              Agent 2   Runs `mvn clean package`
  Archive              Jenkins   Stores the generated JAR as a build artifact

The two stages use separate agents and separate workspaces. Checking out
the repository again on Agent 2 is intentional; files from Agent 1's
workspace are not automatically shared with Agent 2.

After a successful build, open:

**Build Number → Artifacts**

You should see the generated JAR file.

> This is a CI demonstration. It builds and archives a Java JAR; it does
> not deploy the application to a server.

------------------------------------------------------------------------

## 14. Run agents automatically with systemd

The manual inbound-agent commands stop when their processes terminate.
To reconnect agents automatically after VM restarts, configure a systemd
service on each agent.

On Agent 1:

``` bash
multipass shell jenkins-agent1
```

Create the service:

``` bash
sudo nano /etc/systemd/system/jenkins-agent.service
```

Use this template, replacing the controller IP and Agent 1 secret:

``` ini
[Unit]
Description=Jenkins Inbound Agent
After=network.target

[Service]
User=jenkins
WorkingDirectory=/home/jenkins/agent
ExecStart=/usr/bin/java -jar /home/jenkins/agent/agent.jar -url http://MASTER_IP:8080/ -secret AGENT1_SECRET -name agent1 -webSocket -workDir /home/jenkins/agent
Restart=always
RestartSec=10

[Install]
WantedBy=multi-user.target
```

Protect the service file because it contains a secret, then enable the
service:

``` bash
sudo chmod 600 /etc/systemd/system/jenkins-agent.service
sudo systemctl daemon-reload
sudo systemctl enable jenkins-agent
sudo systemctl start jenkins-agent
sudo systemctl status jenkins-agent
```

Repeat on Agent 2, using its own secret and `-name agent2`.

For a more secure production setup, store the secret in a root-readable
environment file or use an approved secrets-management solution rather
than embedding it in the service definition. Ensure the service file and
any secret file are not added to Git.

------------------------------------------------------------------------

## 15. Troubleshooting commands

Run the commands on the relevant machine.

  Issue                          Command
  ------------------------------ ---------------------------------------
  Check all VMs                  `multipass list`
  Get controller IP              `multipass info jenkins-master`
  Check Jenkins service          `sudo systemctl status jenkins`
  Follow Jenkins logs            `sudo journalctl -u jenkins -f`
  Check agent service            `sudo systemctl status jenkins-agent`
  Follow agent logs              `sudo journalctl -u jenkins-agent -f`
  Check Java                     `java -version`
  Check Maven                    `mvn -version`
  Check listening ports          `sudo ss -lntp`
  Test controller connectivity   `curl -I http://MASTER_IP:8080/login`

### Scenario: Agent is offline

Check:

-   Is the agent VM running?
-   Is Java installed and available?
-   Is the controller IP correct?
-   Is port 8080 reachable from the agent?
-   Is the correct agent-specific secret being used?
-   Is another agent process already connected with the same node name?
-   What do the agent service logs show?

### Scenario: Maven build failed

Check:

``` bash
java -version
mvn -version
git --version
```

Then inspect the Jenkins build's Console Output for the first actual
error.

### Scenario: Jenkins is not starting

On the controller:

``` bash
sudo journalctl -u jenkins -n 100
sudo systemctl status jenkins
```

------------------------------------------------------------------------

## 16. Additional practice exercises

After the main project works, try these exercises:

-   [ ] Create a Freestyle job on Agent 1.
-   [ ] Create a Pipeline job on Agent 2.
-   [ ] Run tasks on both agents in parallel using parallel stages.
-   [ ] Configure a GitHub webhook to trigger builds after pushes.
-   [ ] Configure email or Slack build-failure notifications.
-   [ ] Integrate SonarQube for code-quality analysis.
-   [ ] Install Docker on an agent and build a Docker image.
-   [ ] Integrate Trivy to scan the image for vulnerabilities.
-   [ ] Deploy the application to Kubernetes using Helm.
-   [ ] Integrate Argo CD for GitOps continuous delivery.

------------------------------------------------------------------------

## 17. Jenkins interview explanation

**Question: How did you configure Jenkins with one controller and two
agents?**

> I configured a distributed Jenkins architecture with one Jenkins
> controller and two Ubuntu build agents using Multipass. I installed
> Jenkins LTS and Java 21 on the controller, configured two inbound
> agents using WebSocket communication, and assigned separate labels. I
> created a Maven-based Java project integrated with GitHub. Agent 1
> performs source checkout and unit testing, while Agent 2 performs
> application packaging. Finally, Jenkins archives the generated JAR
> artifact.

------------------------------------------------------------------------

## 18. Official documentation

-   [Jenkins installation on
    Linux](https://www.jenkins.io/doc/book/installing/linux/)
-   [Jenkins
    agents](https://www.jenkins.io/doc/book/using/using-agents/)
-   [Jenkins Pipeline](https://www.jenkins.io/doc/book/pipeline/)
-   [Multipass
    documentation](https://canonical.com/multipass/docs/latest/)

------------------------------------------------------------------------

## 19. Completion checklist

-   [ ] Multipass installed on macOS.
-   [ ] Three Ubuntu instances created and running.
-   [ ] Java 21 installed on all three instances.
-   [ ] Jenkins LTS installed and running on the controller.
-   [ ] Jenkins dashboard accessible from the Mac.
-   [ ] Agent 1 connected and Online.
-   [ ] Agent 2 connected and Online.
-   [ ] Agent 1 test job successful.
-   [ ] Agent 2 test job successful.
-   [ ] Maven project created and tested locally.
-   [ ] Maven project pushed to GitHub.
-   [ ] Distributed Jenkins pipeline successful.
-   [ ] JAR artifact archived by Jenkins.

**Final outcome:** A working Jenkins controller-agent lab with two
independent build agents and a GitHub-integrated Maven CI pipeline.
