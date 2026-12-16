@Library('Cumulus@1.3-stable') _
pipeline {
    agent {
        kubernetes {
            inheritFrom 'jenkins-jenkins-agent'
            yaml podBuilder.from([maven.podSpec(25, distro = 'ubuntu'), trivy])
        }
    }
    environment {
        CODELIJST = 'leesgroep'
    }

    stages {
        stage("Setup") {
            steps {
                script {
                    properties([versions.releaseParameters()])
                    if (versions.isRelease()) {
                        def currentVersion = maven.version()
                        env.CURRENTVERSION = currentVersion

                        def version = versions.bump(currentVersion)
                        git.validateTag(version)
                        maven.validateVersion(version)

                        currentBuild.displayName = "Release ${version}"

                        def releaseTag = "release-${version}"
                        env.RELEASE_TAG = releaseTag
                        env.RELEASEVERSION = version
                        echo "${env.CURRENTVERSION}} will be released as ${env.RELEASEVERSION}"
                    }                    
                }
            }
        }
        stage("Controle gegenereerde SKOS") {
            // De SKOS-bestanden in src/main/resources worden lokaal gegenereerd en gecommit,
            // zodat ze in de tag op hun pad staan. Genereer ze hier opnieuw uit src/source
            // en faal als ze afwijken van wat gecommit is
            steps {
                script {
                    maven.goal([goal: 'generate-resources'])
                    sh '''
                        git -c safe.directory="$WORKSPACE" status --porcelain -- src/main/resources > skos-diff.txt
                        if [ -s skos-diff.txt ]; then
                            echo "De gegenereerde SKOS-bestanden wijken af van de gecommitte versie:"
                            cat skos-diff.txt
                            git -c safe.directory="$WORKSPACE" --no-pager diff --stat -- src/main/resources
                            echo "Draai lokaal 'pnpm run create_skos' en commit het resultaat."
                            rm -f skos-diff.txt
                            exit 1
                        fi
                        rm -f skos-diff.txt
                    '''
                }
            }
        }        
        stage('Deploy') {
           when { 
                allOf {
                    expression { env.BRANCH_IS_PRIMARY }
                    expression { !versions.isRelease() }    
                }
            }
           steps {
                script {
                    maven.goal([goal: 'deploy', skipTests: true])
                }
           }
        }
        stage('Verify') {
           when { 
                allOf {
                    expression { !env.BRANCH_IS_PRIMARY }
                    expression { !versions.isRelease() }    
                }
            }
           steps {
                script {
                    maven.goal([goal: 'verify', skipTests: true])
                }
            }
        }

        stage('Trivy') {
            when { 
                allOf {
                    expression { !versions.isRelease() }
                }
            }
            steps {
                script {
                    trivy.scanFilesystem([targetPath: 'pom.xml',
                                          extraArgs: ' --timeout 15m'])
                }
            }
        }
        
        stage("Release") {
            when {
                allOf {
                    expression { versions.isRelease() }
                    expression { env.BRANCH_IS_PRIMARY }
                }
            }
            steps {
                script {
                    maven.goal([goal     : 'release:clean release:prepare release:perform',
                                version  : env.RELEASEVERSION,
                                extraArgs: "-Dtag=${env.RELEASE_TAG}",
                                skipTests: true
                    ])
                    rocketchat.send([
                        channel       : '#dov-devs',
                        message       : "LD codelijst ${env.CODELIJST} v${env.RELEASEVERSION} is released",
                        includeSummary: true
                    ])
                }
            }            
        }
    }
    post {
        failure {
            script {
                rocketchat.notifyAuthor([
                        message       : "build van LD codelijst ${env.CODELIJST} is gefaald",
                        includeSummary: true
                ])
            }
        }
        fixed {
            script {
                rocketchat.notifyAuthor([
                    message: "build van LD codelijst ${env.CODELIJST} is terug groen"
                ])
            }
        }
        always {
            script {
                pipelineSummary()
            }
        }
    }
}
