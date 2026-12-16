/**
 * Copyright (c) 2019 by
 * - Bundesanstalt für Gewässerkunde
 * - Björnsen Beratende Ingenieure GmbH
 * All rights reserved.
 *
 * This file is Free Software under the under the terms of the
 * GNU Lesser General Public License (LGPL >=v3)
 * and comes with ABSOLUTELY NO WARRANTY! Check out the
 * documentation coming with HydPy for details.
 */
package org.hydpy.openda.server;

import java.io.PrintStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.hc.client5.http.HttpResponseException;
import org.apache.hc.client5.http.fluent.Request;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.net.URIBuilder;
import org.apache.hc.core5.util.Timeout;
import org.json.JSONObject;

/**
 * Represents a client calling a HydPy server process which handles the basic http calls.
 *
 * @author Gernot Belger
 */
final class HydPyServerClient
{
  private abstract class Caller<M extends Caller<M>>
  {
    private final String m_instanceId;

    private final List<String> m_methods = new ArrayList<>();

    public Caller( final String instanceId )
    {
      m_instanceId = instanceId;
    }

    public final M method( final String method )
    {
      m_methods.add( method );
      @SuppressWarnings( "unchecked" ) final M me = (M)this;
      return me;
    }

    public final JSONObject execute( ) throws HydPyServerException
    {
      final String methods = String.join( ",", m_methods );

      return doExecute( HydPyServerClient.this, m_instanceId, methods );
    }

    protected abstract JSONObject doExecute( HydPyServerClient client, String instanceId, String methods ) throws HydPyServerException;
  }

  public final class Getter extends Caller<Getter>
  {
    public Getter( final String instanceId )
    {
      super( instanceId );
    }

    @Override
    protected JSONObject doExecute( final HydPyServerClient client, final String instanceId, final String methods ) throws HydPyServerException
    {
      return client.callGet( instanceId, methods );
    }
  }

  public final class Poster extends Caller<Poster>
  {
    private final JSONObject m_body = new JSONObject();

    public Poster( final String instanceId )
    {
      super( instanceId );
    }

    public Poster bodyValue( final String key, final Object value )
    {
      if( m_body.has( key ) )
        throw new IllegalStateException( String.format( "Value for key '%s' already set", key ) );

      m_body.put( key, value );
      return this;
    }

    @Override
    protected JSONObject doExecute( final HydPyServerClient client, final String instanceId, final String methods ) throws HydPyServerException
    {
      return client.callPost( instanceId, methods, m_body );
    }
  }

  private static final String PATH_STATUS = "status"; //$NON-NLS-1$

  private static final String PATH_VERSION = "version"; //$NON-NLS-1$

  private static final String PATH_EXECUTE = "execute"; //$NON-NLS-1$

  private static final String PATH_CLOSE_SERVER = "close_server"; //$NON-NLS-1$

  private static final String PARAMETER_INSTANCE_NUMBER = "id"; //$NON-NLS-1$

  private static final String PARAMETER_METHODS = "methods"; //$NON-NLS-1$

  private final URI m_address;

  private final Timeout m_timeout;

  private final PrintStream m_debugOut;

  private final int m_jsonIndent;

  public HydPyServerClient( final URI address, final PrintStream debugOut, final int jsonIndent, final Timeout timeout )
  {
    m_address = address;
    m_debugOut = debugOut;
    m_jsonIndent = jsonIndent;
    m_timeout = timeout;
  }

  private JSONObject callGet( final URI endpoint, final Timeout timeout ) throws HydPyServerException
  {
    m_debugOut.println( "Calling GET:" );
    m_debugOut.println( endpoint );

    final Request request = Request.get( endpoint );
    return callServer( request, timeout );
  }

  private JSONObject callGetAndParse( final URI endpoint, final Timeout timeout ) throws HydPyServerException
  {
    return callGet( endpoint, timeout );
  }

  private URI buildEndpoint( final String path, final String instanceId, final String methods ) throws HydPyServerException
  {
    try
    {
      final URIBuilder builder = new URIBuilder( m_address ).setPath( path );
      if( instanceId != null )
        builder.addParameter( PARAMETER_INSTANCE_NUMBER, instanceId );
      if( methods != null )
        builder.addParameter( PARAMETER_METHODS, methods );

      return builder.build();
    }
    catch( final URISyntaxException e )
    {
      throw new HydPyServerException( "Invalid uri", e );
    }
  }

  private JSONObject callPostAndParse( final URI endpoint, final Timeout timeout, final JSONObject body ) throws HydPyServerException
  {
    return callPost( endpoint, timeout, body );
  }

  private JSONObject callPost( final URI endpoint, final Timeout timeout, final JSONObject body ) throws HydPyServerException
  {
    m_debugOut.println( "Calling POST:" );
    m_debugOut.println( endpoint );
    m_debugOut.println( body.toString( m_jsonIndent ) );

    final ContentType contentType = ContentType.TEXT_PLAIN.withCharset( StandardCharsets.UTF_8 );

    final String bodyContent = body.toString();

    final Request request = Request.post( endpoint ).bodyString( bodyContent, contentType );

    return callServer( request, timeout );
  }

  private JSONObject callServer( final Request request, final Timeout timeout ) throws HydPyServerException
  {
    try
    {
      return request //
          .connectTimeout( timeout ) //
          // REAMRK: we would need to specify our own http-client in order to define other timeouts
          // .socketTimeout( timeout ) //
          .execute()//
          .handleResponse( new JsonResponseHandler( m_debugOut, m_jsonIndent ) );
    }
    catch( final HttpResponseException e )
    {
      final String message = String.format( "HydPy-Server returned with invalid code: %s / %s", e.getStatusCode(), e.getReasonPhrase() );
      throw new HydPyServerException( message );
    }
    catch( final HydPyServerException e )
    {
      throw e;
    }
    catch( final Exception e )
    {
      throw new HydPyServerException( "Failed to connect to HydPy-Server", e );
    }
  }

  // REMARK: synchronized execute in order to block sequential calls to the same server.
  // Normally this should already happen via the server-side (using non-threaded HttpServer),
  // however we still get sometimes 'Connection Refused' errors if too many calls are made within a small timespan.
  // Enlarging the socket-queue-size does not really help.
  synchronized JSONObject callGet( final String instanceId, final String methods ) throws HydPyServerException
  {
    final URI endpoint = buildEndpoint( PATH_EXECUTE, instanceId, methods );
    return callGetAndParse( endpoint, m_timeout );
  }

  synchronized JSONObject callPost( final String instanceId, final String methods, final JSONObject postBody ) throws HydPyServerException
  {
    final URI endpoint = buildEndpoint( PATH_EXECUTE, instanceId, methods );
    return callPostAndParse( endpoint, m_timeout, postBody );
  }

  public boolean checkStatus( final Timeout timeout ) throws HydPyServerException
  {
    final URI endpoint = buildEndpoint( PATH_STATUS, null, null );
    final JSONObject response = callGetAndParse( endpoint, timeout );

    final String status = response.getString( "status" );
    return "ready".equalsIgnoreCase( status );
  }

  public Version getVersion( final Timeout timeout ) throws HydPyServerException
  {
    final URI endpoint = buildEndpoint( PATH_VERSION, null, null );
    final JSONObject response = callGetAndParse( endpoint, timeout );
    return Version.parse( response.getString( "version" ) );
  }

  public void closeServer( )
  {
    try
    {
      final URI endpoint = buildEndpoint( PATH_CLOSE_SERVER, null, null );
      callGet( endpoint, m_timeout );
    }
    catch( final HydPyServerException e )
    {
      e.printStackTrace();
    }
  }

  public void debugOut( final String name, final String message, final Object... arguments )
  {
    m_debugOut.print( name );
    m_debugOut.print( ": " ); //$NON-NLS-1$
    m_debugOut.format( message, arguments );
    m_debugOut.println();
    m_debugOut.flush();
  }

  public Poster post( final String instanceId )
  {
    return new Poster( instanceId );
  }

  public Getter get( final String instanceId )
  {
    return new Getter( instanceId );
  }
}