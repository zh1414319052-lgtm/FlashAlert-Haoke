def android = docker.image('circleci/android')

node {
    stage 'build'
    git 'https://gitlab.com/jnda/FlashAlert.git'
    android.inside {
        sh 'gradle assembleRelease'
    }

}
