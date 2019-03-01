def android = docker.image('runmymind/docker-android-sdk')

node {
    stage('Initialize'){
        def dockerHome = tool 'docker'
        env.PATH = "${dockerHome}/bin:${env.PATH}"
    }
    stage 'build'
    git 'https://gitlab.com/jnda/FlashAlert.git'
    android.inside {
        sh 'gradle assembleRelease'
    }

}
