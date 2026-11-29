#!/bin/sh
# Lightsail launch script for an Ubuntu instance: paste into "Add launch script" when
# creating the instance. Runs once, as root, on first boot.
set -eu

# 1 GB of swap so a memory spike slows the box down instead of killing the JVM.
fallocate -l 1G /swapfile
chmod 600 /swapfile
mkswap /swapfile
swapon /swapfile
echo '/swapfile none swap sw 0 0' >> /etc/fstab

curl -fsSL https://get.docker.com | sh
usermod -aG docker ubuntu
