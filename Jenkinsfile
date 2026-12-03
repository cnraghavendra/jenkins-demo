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
                    url: 'https://github.com/cnraghavendra/jenkins-demo.git'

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
                    url: 'https://github.com/cnraghavendra/jenkins-demo.git'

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
