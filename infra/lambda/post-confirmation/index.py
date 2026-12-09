"""Trigger post confirmation de Cognito: agrega al usuario registrado al grupo CLIENTE."""
import os

import boto3

cognito = boto3.client("cognito-idp")
GROUP = os.environ.get("DEFAULT_GROUP", "CLIENTE")


def handler(event, context):
    # Solo en registro, no en recuperación de clave.
    if event.get("triggerSource") == "PostConfirmation_ConfirmSignUp":
        cognito.admin_add_user_to_group(
            UserPoolId=event["userPoolId"],
            Username=event["userName"],
            GroupName=GROUP,
        )
    return event
